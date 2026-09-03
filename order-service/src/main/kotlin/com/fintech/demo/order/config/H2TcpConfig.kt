package com.fintech.demo.order.config

import org.h2.tools.Server
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.DisposableBean
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import java.sql.SQLException

/**
 * 【職責】本機 Demo：在同一 JVM 開 H2 TCP，讓 IntelliJ／DataGrip 連到正在跑的 mem DB。
 * 【技巧】Spring 用 `jdbc:h2:mem:fintechdemo`；外部用 `jdbc:h2:tcp://localhost:9093/mem:fintechdemo`。
 * 【概念】mem 庫只活在 process 內；沒有 TCP 時 DataGrip 填 mem URL 會開出另一份空庫。
 * 【邊界】埠被占用（舊 order-service 未停）時只 warn、不讓整個應用啟動失敗；測試關 `spring.h2.tcp.enabled=false`。
 */
@Component
@ConditionalOnProperty(name = ["spring.h2.tcp.enabled"], havingValue = "true", matchIfMissing = true)
class H2TcpConfig(
    @Value("\${spring.h2.tcp.port:9093}") val port: Int,
) : DisposableBean {

    /**
     * 【技巧】直接以 companion 工廠初始化，而非 `init` 內延後賦值：
     *         kotlin-spring 會把 `@Component` 類別開為 open，open 類別的屬性延後賦值會被警告（未來版本為錯誤）。
     */
    private val server: Server? = startTcpServer(port)

    /** 【職責】供 StartupInfoLogger 判斷 TCP 是否真的在聽。 */
    val isRunning: Boolean
        get() = server != null && server.isRunning(false)

    override fun destroy() {
        if (server != null && server.isRunning(false)) {
            server.stop()
        }
    }

    companion object {

        private val log = LoggerFactory.getLogger(H2TcpConfig::class.java)

        /**
         * 【職責】嘗試開啟 H2 TCP Server；埠被占用時只 warn 並回 null。
         * 【概念】啟動失敗不可讓應用整體掛掉——外部連線只是 Demo 便利功能，不是業務必要條件。
         */
        private fun startTcpServer(port: Int): Server? = try {
            val started = Server.createTcpServer("-tcp", "-tcpAllowOthers", "-tcpPort", port.toString())
            started.start()
            log.info(
                "H2 TCP enabled — DataGrip URL: jdbc:h2:tcp://localhost:{}/mem:fintechdemo  (sa / 空白密碼)",
                port,
            )
            started
        } catch (ex: SQLException) {
            log.warn(
                "H2 TCP port {} not started (already in use?). " +
                    "Stop old :order-service:bootRun or set spring.h2.tcp.port. " +
                    "Existing instance may still serve jdbc:h2:tcp://localhost:{}/mem:fintechdemo — {}",
                port,
                port,
                ex.message,
            )
            null
        }
    }
}
