package com.fintech.demo.order

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.cloud.openfeign.EnableFeignClients

/**
 * 【職責】FinTechKotlinDemo【主入口】Application（等同單專案的 main）。
 * 【技巧】`companion object` + `@JvmStatic main` 讓 JVM 主類為本類（非 `OrderServiceApplicationKt`），
 *         `springBoot.mainClass` 才對得上；IntelliJ Run Configuration 選這個類即可最短 Demo。
 * 【概念】其他 *Application 是微服務加開項，不是「不知道開哪個」的替代主入口。
 *
 * ```
 * IntelliJ：Run → OrderServiceApplication（Gradle bootRun；勿用綠箭頭）
 * 前端：cd frontend; npm run dev → http://localhost:5173
 * 帳號：trader1 / password
 * ```
 */
@SpringBootApplication
@EnableFeignClients
class OrderServiceApplication {

    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            runApplication<OrderServiceApplication>(*args)
        }
    }
}
