package com.fintech.demo.order.demo

import com.fintech.demo.order.dto.TopologyResponse
import com.fintech.demo.order.dto.TopologyResponse.ServiceHealth
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import java.time.Instant

/**
 * 【職責】伺服器端探測各服務 actuator health，組裝拓撲燈號。
 * 【技巧】RestClient 短超時；失敗＝紅燈，不拋到 API 呼叫端。
 * 【概念】給前端 PROCESS FLOW 儀表板「環境開到哪」的事實依據。
 */
@Service
class TopologyService(
    @Value("\${fintech.services.gateway-url:http://localhost:8080}") private val gatewayUrl: String,
    @Value("\${fintech.services.order-self-url:http://localhost:8081}") private val orderSelfUrl: String,
    @Value("\${fintech.services.order-self-port:8081}") private val orderSelfPort: Int,
    @Value("\${fintech.services.risk-url:http://localhost:8082}") private val riskUrl: String,
    @Value("\${fintech.services.job-url:http://localhost:8083}") private val jobUrl: String,
    @Value("\${fintech.services.account-url:http://localhost:8084}") private val accountUrl: String,
) {

    private val restClient: RestClient = RestClient.create()

    fun probe(): TopologyResponse {
        val services = listOf(
            probeOne("gateway", "Gateway", 8080, gatewayUrl),
            // 【技巧】自己一定是 UP（能回應這支 API 就代表活著），不必自打 health
            ServiceHealth("order", "Order", orderSelfPort, orderSelfUrl, true),
            probeOne("risk", "Risk", 8082, riskUrl),
            probeOne("job", "Job", 8083, jobUrl),
            probeOne("account", "Account", 8084, accountUrl),
        )
        return TopologyResponse(services.toList(), inferStage(services), Instant.now())
    }

    private fun probeOne(id: String, label: String, port: Int, baseUrl: String?): ServiceHealth {
        val healthUrl = trimSlash(baseUrl) + "/actuator/health"
        return try {
            @Suppress("UNCHECKED_CAST")
            val body = restClient.get()
                .uri(healthUrl)
                .retrieve()
                .body(Map::class.java) as Map<String, Any>?
            val up = body != null && "UP".equals(body["status"].toString(), ignoreCase = true)
            ServiceHealth(id, label, port, baseUrl, up)
        } catch (ex: Exception) {
            ServiceHealth(id, label, port, baseUrl, false)
        }
    }

    companion object {

        /**
         * 【職責】依服務燈號推斷 Demo 展示階段 S0～S3。
         * 【技巧】order 單開＝S1；加 risk＝S2；再加 gateway 或 account＝S3。
         * 【概念】S 階讓觀眾知道「現在展示的是單體、雙服務、還是完整分散式」。
         */
        fun inferStage(services: List<ServiceHealth>): String {
            val order = up(services, "order")
            val risk = up(services, "risk")
            val gateway = up(services, "gateway")
            val account = up(services, "account")
            if (order && risk && (gateway || account)) {
                return "S3"
            }
            if (order && risk) {
                return "S2"
            }
            if (order) {
                return "S1"
            }
            return "S0"
        }

        private fun up(services: List<ServiceHealth>, id: String): Boolean =
            services.any { id == it.id && it.up }

        private fun trimSlash(url: String?): String {
            if (url == null || url.isBlank()) {
                return ""
            }
            return if (url.endsWith("/")) url.substring(0, url.length - 1) else url
        }
    }
}
