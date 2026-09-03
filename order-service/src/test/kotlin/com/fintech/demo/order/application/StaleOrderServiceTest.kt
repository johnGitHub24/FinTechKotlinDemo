package com.fintech.demo.order.application

import com.fintech.demo.order.domain.OrderStatus
import com.fintech.demo.order.infrastructure.OrderEntity
import com.fintech.demo.order.infrastructure.OrderRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * 【職責】驗證逾時待處理訂單的排程取消規則。
 * 【技巧】以 Mockito 提供不同建立時間的訂單，隔離資料庫與時間邊界以外的相依。
 * 【概念】逾時取消只應影響超過門檻且狀態仍為 PENDING 的訂單。
 */
@ExtendWith(MockitoExtension::class)
class StaleOrderServiceTest {

    @Mock
    private lateinit var orderRepository: OrderRepository

    private lateinit var staleOrderService: StaleOrderService

    @BeforeEach
    fun setUp() {
        staleOrderService = StaleOrderService(orderRepository, 30)
    }

    /**
     * CASE STALE-001：Given 新舊兩筆待處理訂單，When 執行逾時取消，Then 僅取消舊訂單。
     */
    @Test
    fun cancelStalePending_shouldCancelOldPendingOnly() {
        val oldPending = OrderEntity()
        oldPending.id = 1L
        oldPending.status = OrderStatus.PENDING
        oldPending.createdAt = Instant.now().minus(60, ChronoUnit.MINUTES)

        val fresh = OrderEntity()
        fresh.id = 2L
        fresh.status = OrderStatus.PENDING
        fresh.createdAt = Instant.now()

        whenever(orderRepository.findAll()).thenReturn(listOf(oldPending, fresh))
        whenever(orderRepository.save(any<OrderEntity>())).thenAnswer { it.getArgument<OrderEntity>(0) }

        val n = staleOrderService.cancelStalePending()
        assertThat(n).isEqualTo(1)
        assertThat(oldPending.status).isEqualTo(OrderStatus.CANCELLED)
        assertThat(fresh.status).isEqualTo(OrderStatus.PENDING)
        verify(orderRepository, times(1)).save(oldPending)
    }
}
