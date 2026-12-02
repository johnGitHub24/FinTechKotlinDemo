package com.fintech.demo.job.application

import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient

/**
 * 【職責】呼叫 order-service 內部 Job API（薄 Job 編排）。
 * 【技巧】`orderUrl` 只在建構期用來組出 [RestClient]，故宣告為單純建構子參數（不留成 property）。
 * 【概念】Service 是 Demo 最常說明的「流程編排」層。
 */
@Service
class RemoteJobTriggerService(
    @Value("\${fintech.order-url}") orderUrl: String,
    @Value("\${fintech.job.token}") private val jobToken: String
) {

    private val restClient: RestClient = RestClient.builder().baseUrl(orderUrl).build()

    /**
     * 【職責】呼叫 order-service 內部端點以取消逾時訂單。
     * 【技巧】以 RestClient 帶 X-Job-Token POST；遠端不可用時記錄 warn 而不讓排程執行緒失敗。
     * 【概念】Job-service 是遠端工作觸發者，不直接耦合 order-service 的資料庫。
     */
    fun triggerCancelStale() {
        try {
            val body = restClient.post()
                .uri("/api/internal/jobs/cancel-stale")
                .header("X-Job-Token", jobToken)
                .retrieve()
                .body(String::class.java)
            log.info("Triggered cancel-stale: {}", body)
        } catch (ex: Exception) {
            // 細節：下游未啟動是 Demo 常態，只記 warn，避免排程執行緒被例外中斷
            log.warn("cancel-stale failed (order-service up?): {}", ex.message)
        }
    }

    companion object {
        private val log: Logger = LoggerFactory.getLogger(RemoteJobTriggerService::class.java)
    }
}
