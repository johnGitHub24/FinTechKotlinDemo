package com.fintech.demo.gateway

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * 【職責】API Gateway 統一入口（P4 補路由；P0 可啟動）。
 * 【技巧】`@SpringBootApplication` 啟動自動組態；`companion object` + `@JvmStatic main`
 *         讓 JVM 主類為本類（非 `GatewayApplicationKt`），Gradle `bootRun`／IntelliJ 才認得。
 * 【概念】採 Spring Cloud Gateway MVC（對齊 TradingSpringCloud）；埠 8080。
 */
@SpringBootApplication
class GatewayApplication {

    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            runApplication<GatewayApplication>(*args)
        }
    }
}
