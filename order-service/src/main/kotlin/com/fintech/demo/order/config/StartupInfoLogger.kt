package com.fintech.demo.order.config

import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ApplicationListener
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import java.io.PrintStream
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets

/**
 * 【職責】Order 就緒後印短橫幅：LOOP 狀態 + 各服務 UP／DOWN（即時探測）。
 * 【技巧】ensure 開啟且尚未通時標 STARTING（不是最終失敗）。
 * 【概念】最終以 [DemoStackBootstrap] 結束後全橫幅 UP 為準。
 */
@Component
@Order(50)
class StartupInfoLogger : ApplicationListener<ApplicationReadyEvent> {

    override fun onApplicationEvent(event: ApplicationReadyEvent) {
        val env = event.applicationContext.environment
        if (!env.getProperty("startup.info.enabled", Boolean::class.javaObjectType, true)) {
            return
        }

        val ensure = env.getProperty("fintech.startup.ensure-stack", Boolean::class.javaObjectType, true)
        val skipDocker = env.getProperty("fintech.startup.ensure-skip-docker", Boolean::class.javaObjectType, false)
        val skipLocust = env.getProperty("fintech.startup.ensure-skip-locust", Boolean::class.javaObjectType, false)

        val order = mark("http://127.0.0.1:8081/actuator/health")
        val risk = startingIf(ensure, mark("http://127.0.0.1:8082/actuator/health"))
        var vite = mark("http://127.0.0.1:5173/login")
        if ("DOWN" == vite) {
            vite = mark("http://localhost:5173/login")
        }
        vite = startingIf(ensure, vite)
        val gateway = startingIf(ensure, mark("http://127.0.0.1:8080/actuator/health"))
        val job = startingIf(ensure, mark("http://127.0.0.1:8083/actuator/health"))
        val account = startingIf(ensure, mark("http://127.0.0.1:8084/actuator/health"))
        val docs = startingIf(ensure, mark("http://127.0.0.1:5500/docs/index.html"))
        val grafana = startingIf(ensure && !skipDocker, mark("http://127.0.0.1:3000/login"))
        val prometheus = startingIf(ensure && !skipDocker, mark("http://127.0.0.1:9090/-/healthy"))
        val locust = startingIf(ensure && !skipLocust, mark("http://127.0.0.1:8089/"))

        val out = PrintStream(System.out, true, StandardCharsets.UTF_8)
        out.println()
        out.println("======== FinTechKotlinDemo Order ready :8081 ========")
        if (ensure) {
            out.println("LOOP: ensure-demo-links -FromOrder 背景進行中（約 3-8 分）")
            out.println("  ※ 目標：橫幅全部 UP（Order/Risk/Vite + Gateway/Job/Account/Docs/監控/Locust）")
            out.println("  log: logs/ensure-from-order.*.log")
            out.println("  skip-docker=$skipDocker  skip-locust=$skipLocust")
        } else {
            out.println("LOOP off — run: .\\demo\\ensure-demo-links.ps1 -FromOrder")
        }
        out.println("-----------------------------------------------")
        out.println(
            "trade-ready  Order " + bracket(order) +
                "  Risk " + bracket(risk) +
                "  Vite " + bracket(vite),
        )
        out.println("-----------------------------------------------")
        line(out, vite, "Vue", "http://localhost:5173/login")
        line(out, order, "Order", "http://localhost:8081  (swagger / h2 / prometheus)")
        line(out, risk, "Risk", "http://localhost:8082")
        line(out, gateway, "Gateway", "http://localhost:8080")
        line(out, job, "Job", "http://localhost:8083")
        line(out, account, "Account", "http://localhost:8084")
        line(out, docs, "Docs", "http://127.0.0.1:5500/docs/index.html")
        line(out, grafana, "Grafana", "http://localhost:3000  (admin / 密碼見 .env GRAFANA_ADMIN_PASSWORD)")
        line(out, prometheus, "Prom", "http://localhost:9090")
        line(out, locust, "Locust", "http://localhost:8089")
        out.println("-----------------------------------------------")
        if (env.getProperty("spring.h2.tcp.enabled", Boolean::class.javaObjectType, true)) {
            val h2Port = env.getProperty("spring.h2.tcp.port", "9093")
            out.println("DataGrip H2: jdbc:h2:tcp://localhost:$h2Port/mem:fintechdemo  (sa / 空白)")
            out.println("  ※ 埠被占用時 H2 TCP 會跳過；先停舊 bootRun 或改 spring.h2.tcp.port")
        }
        out.println(
            "login: trader1 / " +
                env.getProperty("fintech.demo.user-password", "(見 .env DEMO_USER_PASSWORD)") +
                "  (admin 同密碼)",
        )
        out.println("UI:    http://localhost:5173/blueprint")
        out.println("check: .\\demo\\doctor-demo.ps1")
        out.println("fix:   .\\demo\\ensure-demo-links.ps1")
        out.println("================================================")
        out.println()

        log.info(
            "Order ready — ensure={} skipDocker={} skipLocust={}; Risk={} Grafana={} Prom={} Locust={}",
            ensure, skipDocker, skipLocust, risk, grafana, prometheus, locust,
        )
    }

    companion object {

        private val log = LoggerFactory.getLogger(StartupInfoLogger::class.java)

        private fun startingIf(ensure: Boolean, status: String): String =
            if (ensure && "DOWN" == status) "STARTING" else status

        private fun line(out: PrintStream, status: String, name: String, url: String) {
            out.println("%-11s %-8s %s".format(bracket(status), name, url))
        }

        private fun bracket(status: String): String = "[$status]"

        private fun mark(url: String): String = if (probe(url)) "UP" else "DOWN"

        private fun probe(url: String): Boolean {
            var conn: HttpURLConnection? = null
            return try {
                conn = URI.create(url).toURL().openConnection() as HttpURLConnection
                conn.connectTimeout = 800
                conn.readTimeout = 800
                conn.requestMethod = "GET"
                conn.instanceFollowRedirects = true
                val code = conn.responseCode
                code in 200..499
            } catch (ex: Exception) {
                false
            } finally {
                conn?.disconnect()
            }
        }
    }
}
