package com.fintech.demo.account

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.kafka.annotation.EnableKafka

/**
 * 【職責】account-service 啟動入口（帳戶／持倉、Redis 快取、Kafka 入帳）。
 * 【技巧】`@EnableKafka` 常駐；實際 Listener／Topic 以 `fintech.kafka.enabled` 條件載入，本機可關 Kafka。
 *         `companion object` + `@JvmStatic main` 讓 JVM 主類為本類（非 `AccountServiceApplicationKt`）。
 * 【概念】第三業務微服務（:8084）：order 發 trade-events → 本服務入帳並清 cache。
 */
@SpringBootApplication
@EnableKafka
class AccountServiceApplication {

    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            runApplication<AccountServiceApplication>(*args)
        }
    }
}
