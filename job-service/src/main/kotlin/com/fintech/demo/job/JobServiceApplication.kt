package com.fintech.demo.job

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * 【職責】job-service 啟動入口（排程觸發逾時取消）。
 * 【技巧】`@SpringBootApplication` 掃描本模組；實際取消邏輯透過 HTTP 打 order internal API。
 *         `companion object` + `@JvmStatic fun main` 會產生類別上的 static main，供 bootRun／bootJar 使用。
 * 【概念】把排程拆成獨立進程，避免跟交易熱路徑搶執行緒。
 */
@SpringBootApplication
class JobServiceApplication {

    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            runApplication<JobServiceApplication>(*args)
        }
    }
}
