package com.fintech.demo.order.application

import com.fintech.demo.common.dto.RiskCheckResponse
import com.fintech.demo.order.client.AccountSyncService
import com.fintech.demo.order.client.RiskClient
import com.fintech.demo.order.common.BusinessException
import com.fintech.demo.order.domain.OrderSide
import com.fintech.demo.order.domain.OrderStatus
import com.fintech.demo.order.domain.Role
import com.fintech.demo.order.dto.CreateOrderRequest
import com.fintech.demo.order.infrastructure.AccountEntity
import com.fintech.demo.order.infrastructure.AccountRepository
import com.fintech.demo.order.infrastructure.AuditLogEntity
import com.fintech.demo.order.infrastructure.AuditLogRepository
import com.fintech.demo.order.infrastructure.OrderEntity
import com.fintech.demo.order.infrastructure.OrderRepository
import com.fintech.demo.order.infrastructure.PositionEntity
import com.fintech.demo.order.infrastructure.PositionRepository
import com.fintech.demo.order.infrastructure.UserEntity
import com.fintech.demo.order.infrastructure.UserRepository
import com.fintech.demo.order.kafka.OrderEventPublisher
import com.fintech.demo.order.kafka.TradeEventPublisher
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.ObjectProvider
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import java.math.BigDecimal
import java.util.Optional

/**
 * 【職責】覆蓋 TradingService 建單、冪等與風控成交。
 * 【技巧】Mockito 隔離 RiskClient／Repository／Kafka publisher；
 *         Kotlin 以 `whenever` 取代保留字 `when`，並用 `lateinit var` 承接 `@Mock` 注入。
 * 【概念】訂單核心單元測試：happy path 與 reject 路徑都在這。
 */
@ExtendWith(MockitoExtension::class)
class TradingServiceTest {

    @Mock
    lateinit var userRepository: UserRepository

    @Mock
    lateinit var accountRepository: AccountRepository

    @Mock
    lateinit var orderRepository: OrderRepository

    @Mock
    lateinit var positionRepository: PositionRepository

    @Mock
    lateinit var auditLogRepository: AuditLogRepository

    @Mock
    lateinit var riskClient: RiskClient

    @Mock
    lateinit var accountSyncService: AccountSyncService

    @Mock
    lateinit var orderEventPublisher: ObjectProvider<OrderEventPublisher>

    @Mock
    lateinit var tradeEventPublisher: ObjectProvider<TradeEventPublisher>

    lateinit var tradingService: TradingService

    private lateinit var trader: UserEntity

    @BeforeEach
    fun setUp() {
        trader = UserEntity()
        trader.id = 1L
        trader.username = "trader1"
        trader.role = Role.USER
        trader.passwordHash = "password"
        tradingService = TradingService(
            userRepository,
            accountRepository,
            orderRepository,
            positionRepository,
            auditLogRepository,
            riskClient,
            accountSyncService,
            orderEventPublisher,
            tradeEventPublisher,
            SimpleMeterRegistry(),
        )
    }

    /**
     * CASE ORDER-001：Given 合法下單 When create Then 回 PENDING 且 symbol 大寫。
     */
    @Test
    fun ORDER_001_create_shouldPersistPendingOrder() {
        whenever(orderEventPublisher.getIfAvailable()).thenReturn(null)
        whenever(userRepository.findById(1L)).thenReturn(Optional.of(trader))
        whenever(orderRepository.existsByClientOrderId("C1")).thenReturn(false)
        whenever(orderRepository.save(any<OrderEntity>())).thenAnswer { inv ->
            val e = inv.getArgument<OrderEntity>(0)
            e.id = 10L
            e
        }

        val req = CreateOrderRequest()
        req.clientOrderId = "C1"
        req.symbol = "aapl"
        req.side = OrderSide.BUY
        req.quantity = 2
        req.price = BigDecimal("10.00")

        val resp = tradingService.create(1L, req)
        assertThat(resp.status).isEqualTo(OrderStatus.PENDING)
        assertThat(resp.symbol).isEqualTo("AAPL")
        assertThat(resp.username).isEqualTo("trader1")
        verify(auditLogRepository).save(any())
    }

    /**
     * CASE ORDER-002：Given 重複 clientOrderId When create Then 拋 BusinessException。
     */
    @Test
    fun ORDER_002_duplicateClientOrderId_shouldFail() {
        whenever(userRepository.findById(1L)).thenReturn(Optional.of(trader))
        whenever(orderRepository.existsByClientOrderId("DUP")).thenReturn(true)

        val req = CreateOrderRequest()
        req.clientOrderId = "DUP"
        req.symbol = "AAPL"
        req.side = OrderSide.BUY
        req.quantity = 1
        req.price = BigDecimal("1.00")

        assertThatThrownBy { tradingService.create(1L, req) }
            .isInstanceOf(BusinessException::class.java)
    }

    /**
     * CASE ORDER-005：Given 風控通過 When execute Then ACCEPTED 且扣現金。
     * CASE FLOW-005：成交後餘額與持倉由同一 execute 路徑更新。
     */
    @Test
    fun ORDER_005_FLOW_005_execute_whenRiskAllows_shouldAcceptAndDeductCash() {
        whenever(tradeEventPublisher.getIfAvailable()).thenReturn(null)
        whenever(userRepository.findById(1L)).thenReturn(Optional.of(trader))
        val pending = OrderEntity()
        pending.id = 5L
        pending.userId = 1L
        pending.symbol = "AAPL"
        pending.side = OrderSide.BUY
        pending.quantity = 10
        pending.price = BigDecimal("100.00")
        pending.status = OrderStatus.PENDING
        whenever(orderRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(pending))

        val account = AccountEntity()
        account.userId = 1L
        account.cashBalance = BigDecimal("5000.00")
        whenever(accountRepository.findByUserId(1L)).thenReturn(Optional.of(account))
        whenever(riskClient.check(any())).thenReturn(RiskCheckResponse.ok())
        whenever(positionRepository.findByUserIdAndSymbol(1L, "AAPL")).thenReturn(Optional.empty())
        whenever(orderRepository.save(any<OrderEntity>())).thenAnswer { it.getArgument<OrderEntity>(0) }
        whenever(accountRepository.save(any<AccountEntity>())).thenAnswer { it.getArgument<AccountEntity>(0) }
        whenever(positionRepository.save(any<PositionEntity>())).thenAnswer { it.getArgument<PositionEntity>(0) }

        val resp = tradingService.execute(1L, 5L)
        assertThat(resp.status).isEqualTo(OrderStatus.ACCEPTED)
        assertThat(account.cashBalance!!).isEqualByComparingTo("4000.00")
        verify(accountSyncService).syncTrade(any())
        assertThat(resp.demoTrace).isNotNull()
        assertThat(resp.demoTrace!!.action).isEqualTo("EXECUTE")
        assertThat(resp.demoTrace!!.hops).anyMatch { "risk-service" == it.service && it.ok }
    }

    /**
     * CASE ORDER-006：Given 風控拒絕 When execute Then REJECTED 且現金不變。
     */
    @Test
    fun ORDER_006_execute_whenRiskRejects_shouldMarkRejected() {
        whenever(userRepository.findById(1L)).thenReturn(Optional.of(trader))
        val pending = OrderEntity()
        pending.id = 5L
        pending.userId = 1L
        pending.symbol = "AAPL"
        pending.side = OrderSide.BUY
        pending.quantity = 10
        pending.price = BigDecimal("100.00")
        pending.status = OrderStatus.PENDING
        whenever(orderRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(pending))

        val account = AccountEntity()
        account.userId = 1L
        account.cashBalance = BigDecimal("5000.00")
        whenever(accountRepository.findByUserId(1L)).thenReturn(Optional.of(account))
        whenever(riskClient.check(any())).thenReturn(RiskCheckResponse.reject("notional exceeds max"))
        whenever(orderRepository.save(any<OrderEntity>())).thenAnswer { it.getArgument<OrderEntity>(0) }

        val resp = tradingService.execute(1L, 5L)
        assertThat(resp.status).isEqualTo(OrderStatus.REJECTED)
        assertThat(account.cashBalance!!).isEqualByComparingTo("5000.00")
        assertThat(resp.demoTrace).isNotNull()
        assertThat(resp.demoTrace!!.hops).anyMatch { "risk-service" == it.service && !it.ok }
    }

    /**
     * CASE ORDER-007：Given PENDING 訂單 When cancel Then CANCELLED。
     * CASE FLOW-006：取消後歷程狀態與整合層同一契約。
     */
    @Test
    fun ORDER_007_FLOW_006_cancelPending_shouldMarkCancelled() {
        whenever(userRepository.findById(1L)).thenReturn(Optional.of(trader))
        val pending = OrderEntity()
        pending.id = 7L
        pending.userId = 1L
        pending.clientOrderId = "CXL"
        pending.symbol = "TSLA"
        pending.side = OrderSide.BUY
        pending.quantity = 1
        pending.price = BigDecimal("200.00")
        pending.status = OrderStatus.PENDING
        whenever(orderRepository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(pending))
        whenever(orderRepository.save(any<OrderEntity>())).thenAnswer { it.getArgument<OrderEntity>(0) }

        val resp = tradingService.cancel(1L, 7L)
        assertThat(resp.status).isEqualTo(OrderStatus.CANCELLED)
        verify(auditLogRepository).save(any())
    }

    /**
     * CASE ORDER-008：Given 分頁查詢 When list Then meta.page 與 size 正確，且列上有 username。
     * CASE FLOW-007：ADMIN／USER 列表皆走同一 list 契約。
     */
    @Test
    fun ORDER_008_FLOW_007_list_shouldReturnPagedMeta() {
        val row = OrderEntity()
        row.id = 1L
        row.userId = 1L
        row.clientOrderId = "L1"
        row.symbol = "AAPL"
        row.side = OrderSide.BUY
        row.quantity = 1
        row.price = BigDecimal("10.00")
        row.status = OrderStatus.PENDING
        whenever(userRepository.findById(1L)).thenReturn(Optional.of(trader))
        whenever(orderRepository.findByUserIdAndOptionalStatus(eq(1L), isNull(), any<Pageable>()))
            .thenReturn(PageImpl(listOf(row), PageRequest.of(0, 10), 1))

        val page = tradingService.list(1L, false, null, 0, 10)
        assertThat(page.meta.page).isEqualTo(0)
        assertThat(page.meta.size).isEqualTo(10)
        assertThat(page.data).hasSize(1)
        assertThat(page.data.first().username).isEqualTo("trader1")
    }

    /**
     * CASE FLOW-003：Given 審計紀錄 When auditLogs Then 分頁映射 DTO。
     */
    @Test
    fun FLOW_003_auditLogs_shouldMapPaged() {
        val log = AuditLogEntity()
        log.id = 1L
        log.action = "ORDER_CREATED"
        log.resource = "orders/1"
        log.detail = "ok"
        log.username = "trader1"
        whenever(auditLogRepository.findAllByOrderByCreatedAtDesc(any<Pageable>()))
            .thenReturn(PageImpl(listOf(log), PageRequest.of(0, 10), 1))

        val page = tradingService.auditLogs(0, 10)
        assertThat(page.data).hasSize(1)
        assertThat(page.data.first().action).isEqualTo("ORDER_CREATED")
        assertThat(page.meta.page).isEqualTo(0)
    }

    /**
     * CASE FLOW-004：Given 帳戶與持倉 When 查詢入口資料 Then 回傳餘額／持倉／商品。
     */
    @Test
    fun FLOW_004_portalQueries_shouldReturnAccountPositionSymbols() {
        val account = AccountEntity()
        account.userId = 1L
        account.cashBalance = BigDecimal("85000.00")
        account.currency = "TWD"
        whenever(accountRepository.findByUserId(1L)).thenReturn(Optional.of(account))
        val pos = PositionEntity()
        pos.userId = 1L
        pos.symbol = "AAPL"
        pos.quantity = 100
        pos.avgPrice = BigDecimal("150.00")
        whenever(positionRepository.findByUserId(1L)).thenReturn(listOf(pos))

        val acc = tradingService.account(1L)
        val positions = tradingService.positions(1L)
        assertThat(acc.cashBalance!!).isEqualByComparingTo("85000.00")
        assertThat(positions).hasSize(1)
        assertThat(positions.first().symbol).isEqualTo("AAPL")
        assertThat(tradingService.symbols()).isNotEmpty()
    }
}
