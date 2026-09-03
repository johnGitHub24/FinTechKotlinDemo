package com.fintech.demo.account.config

import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ApplicationListener
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component
import java.io.PrintStream
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets

/**
 * 【職責】應用就緒後於 Console 印出常用 URL，並對 HTTP 入口探測 UP／DOWN。
 * 【技巧】聽 [ApplicationReadyEvent]；開關來自 `startup.info.*`；UTF-8 [PrintStream]；
 *         探測超時短（800ms），失敗當 DOWN，不擋啟動。
 *         Boolean 型 property 一律用 `Boolean::class.javaObjectType`（`java.lang.Boolean`）；
 *         若寫 `Boolean::class.java` 會變成原始型別 `boolean.class`，Environment 的三參數多載對不上。
 * 【概念】開發便利＋Loop 驗服務：bootRun 後應看到框線與本服務 [UP]。關聯服務未起則 [DOWN]（提示，非失敗）。
 * 【邊界】不負責啟動下游／Docker；不把探測當 Gate（Gate 仍是 `scripts/check.ps1`）。
 * 編碼：JVM `-Dstdout.encoding=UTF-8` + IDE Console UTF-8
 * （見 eos-minimal/knowledge/startup-info-logger-encoding.md）
 */
@Component
class StartupInfoLogger : ApplicationListener<ApplicationReadyEvent> {

    override fun onApplicationEvent(event: ApplicationReadyEvent) {
        val env = event.applicationContext.environment
        if (env.getProperty("startup.info.enabled", Boolean::class.javaObjectType, true) == false) {
            return
        }

        val project = env.getProperty("startup.info.project-name", "FinTechKotlinDemo Account")
        val port = env.getProperty("server.port", "8084")
        val base = "http://localhost:$port"
        val frontend = env.getProperty("startup.info.frontend", "none")
        val auth = env.getProperty("startup.info.auth", Boolean::class.javaObjectType, false) == true
        val h2 = env.getProperty("startup.info.h2", Boolean::class.javaObjectType, true) != false
        val apiDocs = env.getProperty("startup.info.api-docs", Boolean::class.javaObjectType, true) != false
        val probe = env.getProperty("startup.info.probe", Boolean::class.javaObjectType, true) == true

        val out = utf8Out()
        out.println()
        out.println("╔════════════════════════════════════════════════════════════════════════╗")
        out.printf("║  %-70s║%n", "$project 後端已啟動 — 使用連結")
        out.println("╠════════════════════════════════════════════════════════════════════════╣")
        out.println("║ 【後端 API / 工具】                                                      ║")
        link(out, probe, "健康檢查", "$base/actuator/health")
        link(out, probe, "應用資訊", "$base/actuator/info")
        if (apiDocs) {
            link(out, probe, "Swagger UI", "$base/swagger-ui.html")
            link(out, probe, "OpenAPI JSON", base + env.getProperty("springdoc.api-docs.path", "/v3/api-docs"))
        }
        if (h2) {
            link(out, probe, "H2 Console", "$base/h2-console")
            val jdbc = env.getProperty("spring.datasource.url", "jdbc:h2:mem:accountdb")
            out.printf("║   H2 JDBC URL  %s  帳號 sa  密碼 (空白)%n", jdbc)
            if (env.getProperty("spring.h2.tcp.enabled", Boolean::class.javaObjectType, true) != false) {
                val h2Port = env.getProperty("spring.h2.tcp.port", "9094")
                out.printf("║   DataGrip     jdbc:h2:tcp://localhost:%s/mem:accountdb  (sa / 空白)%n", h2Port)
            }
            if (env.getProperty("fintech.redis.enabled", Boolean::class.javaObjectType, true) != false) {
                val rhost = env.getProperty("spring.data.redis.host", "localhost")
                val rport = env.getProperty("spring.data.redis.port", "6379")
                out.printf("║   Redis        %s:%s  key account:{id} / positions:{id}%n", rhost, rport)
            }
        }

        if (!"none".equals(frontend, ignoreCase = true)) {
            out.println("╠════════════════════════════════════════════════════════════════════════╣")
            if ("static".equals(frontend, ignoreCase = true)) {
                out.println("║ 【前台】同埠靜態資源                                                      ║")
                link(out, probe, "首頁", base + env.getProperty("startup.info.home-path", "/"))
                for (path in extraPaths(env)) {
                    link(out, probe, "額外", base + path)
                }
            } else if ("vite".equals(frontend, ignoreCase = true)) {
                val feBase = "http://localhost:" + env.getProperty("startup.info.frontend-port", "5173")
                out.println("║ 【前台 Vue】需另執行 Frontend (Vite) 或 Full Stack                         ║")
                if (auth) {
                    link(out, probe, "登入頁", feBase + env.getProperty("startup.info.login-path", "/login"))
                }
                link(out, probe, "主頁", feBase + env.getProperty("startup.info.home-path", "/"))
            }
            if (auth) {
                out.printf(
                    "║   預設帳號     %s / %s%n",
                    env.getProperty("startup.info.default-user", "admin"),
                    env.getProperty("startup.info.default-pass", "admin123"),
                )
            }
        }

        if ("none".equals(frontend, ignoreCase = true)) {
            for (path in extraPaths(env)) {
                link(out, probe, "額外", base + path)
            }
        }

        val related = relatedUrls(env)
        if (related.isNotEmpty()) {
            out.println("╠════════════════════════════════════════════════════════════════════════╣")
            out.println("║ 【關聯服務】（未啟動則 DOWN，不擋本服務）                                   ║")
            for (item in related) {
                val bar = item.indexOf('|')
                if (bar <= 0 || bar >= item.length - 1) {
                    continue
                }
                link(out, probe, item.substring(0, bar).trim(), item.substring(bar + 1).trim())
            }
        }

        out.println("╚════════════════════════════════════════════════════════════════════════╝")
        out.println()
        log.info("{} ready - frontend={} probe={} | {}", project, frontend, probe, "$base/actuator/health")
    }

    private fun link(out: PrintStream, probe: Boolean, label: String, url: String?) {
        var mark = ""
        if (probe && url != null && url.startsWith("http")) {
            mark = "  [" + (if (isUp(url)) "UP" else "DOWN") + "]"
        }
        out.printf("║   %-12s %s%s%n", label, url, mark)
    }

    private fun isUp(url: String): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            conn = URI.create(url).toURL().openConnection() as HttpURLConnection
            conn.connectTimeout = 800
            conn.readTimeout = 800
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = true
            conn.responseCode in 200..499
        } catch (ex: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    /** UTF-8 banner；需 JVM stdout.encoding=UTF-8 與 IDE Console UTF-8。 */
    private fun utf8Out(): PrintStream = PrintStream(System.out, true, StandardCharsets.UTF_8)

    private fun extraPaths(env: Environment): List<String> = indexedOrCsv(env, "startup.info.extra-paths")

    private fun relatedUrls(env: Environment): List<String> = indexedOrCsv(env, "startup.info.related-urls")

    /**
     * 【職責】讀取索引式（`key[0]`、`key[1]`…）或 CSV 形式的多值設定。
     * 【技巧】索引式優先；`extra-paths` 自動補前導 `/`（含 `|` 的 `label|url` 不補）。
     * 【概念】同一份鍵在 yml 可寫成清單或逗號字串，兩種都要吃。
     */
    private fun indexedOrCsv(env: Environment, key: String): List<String> {
        val first = env.getProperty("${key}[0]")
        if (!first.isNullOrBlank()) {
            val values = mutableListOf<String>()
            var i = 0
            while (true) {
                val p = env.getProperty("${key}[$i]")
                if (p.isNullOrBlank()) {
                    break
                }
                val v = p.trim()
                values.add(if (key.endsWith("extra-paths") && !v.startsWith("/")) "/$v" else v)
                i++
            }
            return values
        }
        val raw = env.getProperty(key)
        if (raw.isNullOrBlank()) {
            return emptyList()
        }
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { if (key.endsWith("extra-paths") && !it.startsWith("/") && !it.contains("|")) "/$it" else it }
    }

    private companion object {
        private val log = LoggerFactory.getLogger(StartupInfoLogger::class.java)
    }
}
