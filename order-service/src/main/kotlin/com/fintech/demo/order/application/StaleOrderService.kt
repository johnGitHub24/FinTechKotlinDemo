package com.fintech.demo.order.application

import com.fintech.demo.order.domain.OrderStatus
import com.fintech.demo.order.infrastructure.OrderRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * 【職責】逾時 PENDING 訂單取消（Job 呼叫）。
 * 【技巧】門檻分鐘數以 `@Value` 外置；整批更新在同一交易內完成。
 * 【概念】Service 是 Demo 最常說明的「流程編排」層。
 */
@Service
class StaleOrderService(
    private val orderRepository: OrderRepository,
    @Value("\${fintech.job.stale-order-minutes:30}") private val staleMinutes: Int,
) {

    /**
     * 【職責】取消超過設定分鐘數仍為 PENDING 的訂單，並回傳取消數量。
     * 【技巧】以 Instant 閾值過濾後逐筆更新狀態，確保整批更新位於同一交易內。
     * 【概念】排程取消是逾時補償機制，避免未成交訂單永久停留在狀態機中。
     */
    @Transactional
    fun cancelStalePending(): Int {
        val threshold = Instant.now().minus(staleMinutes.toLong(), ChronoUnit.MINUTES)
        val stale = orderRepository.findAll()
            .filter { it.status == OrderStatus.PENDING }
            .filter { it.createdAt != null && it.createdAt!!.isBefore(threshold) }
        for (order in stale) {
            order.status = OrderStatus.CANCELLED
            orderRepository.save(order)
        }
        if (stale.isNotEmpty()) {
            log.info("Cancelled {} stale PENDING orders older than {} minutes", stale.size, staleMinutes)
        }
        return stale.size
    }

    companion object {
        private val log = LoggerFactory.getLogger(StaleOrderService::class.java)
    }
}
