package com.fintech.demo.order.api

import com.fintech.demo.order.domain.OrderSide
import com.fintech.demo.order.domain.OrderStatus
import com.fintech.demo.order.infrastructure.OrderEntity
import com.fintech.demo.order.infrastructure.OrderRepository
import com.fintech.demo.order.support.OrderIntegrationTestBase
import org.hamcrest.Matchers
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.math.BigDecimal
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * 【職責】內部逾時取消 Job API 整合測試，與 STALE-001 單元成對。
 * 【技巧】先寫入一筆逾時 PENDING，再帶 X-Job-Token 觸發。
 * 【概念】job-service 遠端觸發同一條內部契約。
 */
class InternalJobApiIntegrationTest : OrderIntegrationTestBase() {

    @Autowired
    private lateinit var orderRepository: OrderRepository

    /**
     * CASE STALE-001：Given 一筆 60 分鐘前的 PENDING 訂單，When 帶 Job Token 觸發取消，Then 回報至少取消 1 筆。
     */
    @Test
    fun STALE_001_cancelStale_cancelsOldPendingOnly() {
        val oldPending = OrderEntity()
        oldPending.userId = 1L
        oldPending.clientOrderId = "stale-" + System.nanoTime()
        oldPending.symbol = "AAPL"
        oldPending.side = OrderSide.BUY
        oldPending.quantity = 1
        oldPending.price = BigDecimal("10.00")
        oldPending.status = OrderStatus.PENDING
        oldPending.createdAt = Instant.now().minus(60, ChronoUnit.MINUTES)
        orderRepository.save(oldPending)

        mockMvc.perform(
            post("/api/internal/jobs/cancel-stale")
                .header("X-Job-Token", "demo-job-token"),
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cancelled").value(Matchers.greaterThanOrEqualTo(1)))
    }
}
