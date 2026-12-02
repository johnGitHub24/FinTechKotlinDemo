package com.fintech.demo.order.config

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ApplicationListener
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import java.io.File
import java.io.PrintStream
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 【職責】Order 就緒後自動跑 Loop Engineering：`demo/ensure-demo-links.ps1 -FromOrder`。
 * 【技巧】背景執行；失敗會重試，直到橫幅服務全 UP（或耗盡重試）。
 * 【概念】Windows 上 bat／npm 必須用 cmd /c（腳本內已根修）；FromOrder 跳過 javadoc／test 長工。
 * 【邊界】省 RAM：`ensure-skip-docker`／`ensure-skip-locust`；測試關 `ensure-stack=false`。
 */
@Component
@Order(100)
@ConditionalOnProperty(
    name = ["fintech.startup.ensure-stack"],
    havingValue = "true",
    matchIfMissing = true,
)
class DemoStackBootstrap(
    @Value("\${fintech.startup.ensure-skip-docker:false}") private val skipDocker: Boolean,
    @Value("\${fintech.startup.ensure-skip-locust:false}") private val skipLocust: Boolean,
    /** 【概念】Demo 種子帳密（來自 .env DEMO_USER_PASSWORD），只用於橫幅顯示，不做任何驗證。 */
    @Value("\${fintech.demo.user-password}") private val demoPassword: String,
) : ApplicationListener<ApplicationReadyEvent> {

    /**
     * 【職責】非同步觸發 ensure-demo-links，避免拖慢 ApplicationReady。
     */
    override fun onApplicationEvent(event: ApplicationReadyEvent) {
        if (!STARTED.compareAndSet(false, true)) {
            return
        }
        val script = resolveEnsureScript()
        if (script == null) {
            log.warn(
                "ensure-demo-links.ps1 not found — skip auto stack. " +
                    "Run .\\demo\\ensure-demo-links.ps1 manually.",
            )
            return
        }
        val t = Thread({ runEnsure(script) }, "demo-stack-ensure")
        t.isDaemon = true
        t.start()
        log.info("LOOP ensure-demo-links started in background: {}", script)
    }

    private fun runEnsure(script: Path) {
        val out = PrintStream(System.out, true, StandardCharsets.UTF_8)
        try {
            val root = script.parent.parent
            val outLog = root.resolve("logs").resolve("ensure-from-order.out.log")
            val errLog = root.resolve("logs").resolve("ensure-from-order.err.log")
            Files.createDirectories(outLog.parent)

            var code = -1
            for (attempt in 1..MAX_SCRIPT_ATTEMPTS) {
                val cmd = buildEnsureCommand(script)
                if (cmd.isEmpty()) {
                    break
                }
                val pb = ProcessBuilder(cmd)
                pb.directory(root.toFile())
                // 追加寫入，保留上一輪診斷
                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(outLog.toFile()))
                pb.redirectError(ProcessBuilder.Redirect.appendTo(errLog.toFile()))
                Files.writeString(
                    outLog,
                    System.lineSeparator() +
                        "===== DemoStackBootstrap attempt $attempt/$MAX_SCRIPT_ATTEMPTS" +
                        " =====" + System.lineSeparator(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND,
                )
                val p = pb.start()
                code = p.waitFor()
                if (code == 0 && isTradeReady()) {
                    break
                }
                log.warn(
                    "LOOP ensure attempt {}/{} exit={} tradeReady={}",
                    attempt, MAX_SCRIPT_ATTEMPTS, code, isTradeReady(),
                )
                if (attempt < MAX_SCRIPT_ATTEMPTS) {
                    Thread.sleep(5_000L)
                }
            }

            out.println()
            out.println("======== LOOP ensure finished (exit $code) ========")
            out.println("  log: logs/ensure-from-order.out.log")
            printStackStatus(out, demoPassword)
            out.println("==========================================================")
            out.println()

            if (code == 0 && isTradeReady()) {
                log.info("LOOP ensure-demo-links OK — banner stack ready. See logs/ensure-from-order.*.log")
            } else {
                log.warn(
                    "LOOP ensure-demo-links exit={} tradeReady={} — " +
                        "see logs/ensure-from-order.*.log then .\\demo\\doctor-demo.ps1 -Fix",
                    code, isTradeReady(),
                )
            }
        } catch (ex: Exception) {
            log.warn("LOOP ensure-demo-links failed to start: {}", ex.toString())
            out.println("LOOP ensure failed to start: $ex")
        }
    }

    private fun buildEnsureCommand(script: Path): List<String> {
        val shell = resolvePowerShellExecutable()
        if (shell == null) {
            log.warn("PowerShell not found (need powershell.exe or pwsh) — skip ensure-demo-links")
            return emptyList()
        }
        val cmd = mutableListOf<String>()
        cmd.add(shell)
        cmd.add("-NoProfile")
        if (shell.lowercase().contains("powershell")) {
            cmd.add("-ExecutionPolicy")
            cmd.add("Bypass")
        }
        cmd.add("-File")
        cmd.add(script.toAbsolutePath().toString())
        cmd.add("-FromOrder")
        if (skipDocker) {
            cmd.add("-SkipDocker")
        }
        if (skipLocust) {
            cmd.add("-SkipLocust")
        }
        return cmd
    }

    companion object {

        private val log = LoggerFactory.getLogger(DemoStackBootstrap::class.java)
        private val STARTED = AtomicBoolean(false)

        /** FromOrder 腳本整輪失敗時的額外重試次數（腳本內部已有 round）。 */
        private const val MAX_SCRIPT_ATTEMPTS = 2

        /**
         * 【技巧】Windows 用 powershell.exe；Linux/macOS 用 pwsh（若已安裝）。
         */
        private fun resolvePowerShellExecutable(): String? {
            val windows = System.getProperty("os.name", "").lowercase().contains("win")
            if (windows) {
                return "powershell.exe"
            }
            if (isOnPath("pwsh")) {
                return "pwsh"
            }
            return null
        }

        private fun isOnPath(name: String): Boolean {
            val path = System.getenv("PATH")
            if (path == null || path.isBlank()) {
                return false
            }
            val sep = File.pathSeparator
            for (dir in path.split(sep)) {
                val exe = File(dir, name)
                if (exe.isFile && exe.canExecute()) {
                    return true
                }
            }
            return false
        }

        /**
         * 【目的】LOOP 結束後重印橫幅服務狀態（與啟動快照分開）。
         */
        private fun printStackStatus(out: PrintStream, demoPassword: String) {
            val order = probe("http://127.0.0.1:8081/actuator/health")
            val risk = probe("http://127.0.0.1:8082/actuator/health")
            val vite = probe("http://127.0.0.1:5173/login") || probe("http://localhost:5173/login")
            val gateway = probe("http://127.0.0.1:8080/actuator/health")
            val job = probe("http://127.0.0.1:8083/actuator/health")
            val account = probe("http://127.0.0.1:8084/actuator/health")
            val docs = probe("http://127.0.0.1:5500/docs/index.html")
            val grafana = probe("http://127.0.0.1:3000/login")
            val prom = probe("http://127.0.0.1:9090/-/healthy")
            val locust = probe("http://127.0.0.1:8089/")
            out.println("trade-ready  Order [" + up(order) + "]  Risk [" + up(risk) + "]  Vite [" + up(vite) + "]")
            out.println(
                "stack        Gateway [" + up(gateway) + "]  Job [" + up(job) +
                    "]  Account [" + up(account) + "]",
            )
            out.println(
                "             Docs [" + up(docs) + "]  Grafana [" + up(grafana) +
                    "]  Prom [" + up(prom) + "]  Locust [" + up(locust) + "]",
            )
            if (order && risk && vite) {
                out.println("TRADE-READY OK → http://127.0.0.1:5173/login  (trader1 / $demoPassword)")
            } else {
                out.println("TRADE-READY FAIL — run: .\\demo\\ensure-demo-links.ps1 -FromOrder")
            }
        }

        private fun up(ok: Boolean): String = if (ok) "UP" else "DOWN"

        private fun isTradeReady(): Boolean {
            val order = probe("http://127.0.0.1:8081/actuator/health")
            val risk = probe("http://127.0.0.1:8082/actuator/health")
            val vite = probe("http://127.0.0.1:5173/login") || probe("http://localhost:5173/login")
            return order && risk && vite
        }

        private fun probe(url: String): Boolean {
            var conn: HttpURLConnection? = null
            return try {
                conn = URI.create(url).toURL().openConnection() as HttpURLConnection
                conn.connectTimeout = 800
                conn.readTimeout = 800
                conn.requestMethod = "GET"
                val code = conn.responseCode
                code in 200..499
            } catch (ex: Exception) {
                false
            } finally {
                conn?.disconnect()
            }
        }

        /**
         * 【職責】從 user.dir 往上找專案根的 ensure 腳本（相容 IntelliJ 從模組目錄啟動）。
         */
        fun resolveEnsureScript(): Path? {
            var dir: Path? = Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize()
            var i = 0
            while (i < 6 && dir != null) {
                val candidate = dir.resolve("demo").resolve("ensure-demo-links.ps1")
                if (Files.isRegularFile(candidate)) {
                    return candidate
                }
                val parent = dir.parent
                if (parent == null || parent == dir) {
                    break
                }
                dir = parent
                i++
            }
            val alt = File("demo/ensure-demo-links.ps1")
            if (alt.isFile) {
                return alt.toPath().toAbsolutePath()
            }
            return null
        }
    }
}
