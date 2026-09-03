package com.fintech.demo.risk

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * 【職責】risk-service 啟動入口（名義金額風控 — P5）。
 * 【技巧】`@SpringBootApplication` 啟動自動組態；`companion object` + `@JvmStatic fun main`
 *         會編譯成類別上的 static main，Spring Boot Gradle plugin 才找得到 mainClass。
 * 【概念】P0 僅健康檢查骨架，對齊 SPEC 埠 8082。
 */
@SpringBootApplication
class RiskServiceApplication {

    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            runApplication<RiskServiceApplication>(*args)
        }
    }
}
