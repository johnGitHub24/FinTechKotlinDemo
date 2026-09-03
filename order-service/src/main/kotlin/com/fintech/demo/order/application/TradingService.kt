package com.fintech.demo.order.application

import com.fintech.demo.common.dto.PageResponse
import com.fintech.demo.common.dto.RiskCheckRequest
import com.fintech.demo.common.event.TradeExecutedEvent
import com.fintech.demo.order.aop.Audited
import com.fintech.demo.order.client.AccountSyncService
import com.fintech.demo.order.client.RiskClient
import com.fintech.demo.order.common.BusinessException
import com.fintech.demo.order.common.NotFoundException
import com.fintech.demo.order.demo.DemoGatewayHintFilter
import com.fintech.demo.order.demo.DemoTraceFactory
import com.fintech.demo.order.domain.OrderSide
import com.fintech.demo.order.domain.OrderStatus
import com.fintech.demo.order.dto.AccountResponse
import com.fintech.demo.order.dto.AuditLogResponse
import com.fintech.demo.order.dto.CreateOrderRequest
import com.fintech.demo.order.dto.DemoTrace
import com.fintech.demo.order.dto.OrderResponse
import com.fintech.demo.order.dto.PositionResponse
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
import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry
import org.springframework.beans.factory.ObjectProvider
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 【職責】訂單交易核心：建單、Feign 風控、成交、取消、帳本與審計。
 * 【技巧】execute 以固定 URL Feign 呼叫 risk-service；Kafka publisher 用 ObjectProvider 可選啟用。
 * 【概念】微服務拆分後，成交路徑必須真實連到 :8082，才符合分散式設計敘事。
 */
@Service
@Transactional
class TradingService(
    private val userRepository: UserRepository,
    private val accountRepository: AccountRepository,
    private val orderRepository: OrderRepository,
    private val positionRepository: PositionRepository,
    private val auditLogRepository: AuditLogRepository,
    private val riskClient: RiskClient,
    private val accountSyncService: AccountSyncService,
    private val orderEventPublisher: ObjectProvider<OrderEventPublisher>,
    private val tradeEventPublisher: ObjectProvider<TradeEventPublisher>,
    meterRegistry: MeterRegistry,
) {

    private val ordersCreatedCounter: Counter = Counter.builder("fintech.orders.created")
        .description("Number of orders created")
        .register(meterRegistry)

    /**
     * 【職責】建立 PENDING 訂單（冪等鍵 clientOrderId）。
     * 【技巧】symbol 統一轉大寫；成功後可選發 Kafka order-events。
     * 【概念】建單 ≠ 成交：先落單再 execute，方便風控與取消。
     *
     * @param userId 登入使用者
     * @param request 下單內容
     * @return 新建訂單
     */
    @Audited(action = "ORDER_CREATED")
    fun create(userId: Long, request: CreateOrderRequest): OrderResponse {
        requireUser(userId)
        // 細節：同一 clientOrderId 不可重複，防止前端重送造成雙單
        if (orderRepository.existsByClientOrderId(request.clientOrderId!!)) {
            throw BusinessException("clientOrderId already exists")
        }
        val entity = OrderEntity()
        entity.userId = userId
        entity.clientOrderId = request.clientOrderId
        entity.symbol = request.symbol!!.uppercase()
        entity.side = request.side
        entity.quantity = request.quantity
        entity.price = request.price
        entity.status = OrderStatus.PENDING
        val saved = orderRepository.save(entity)
        ordersCreatedCounter.increment()
        writeAudit(
            usernameOf(userId),
            "ORDER_CREATED",
            "orders/" + saved.id,
            saved.side.toString() + " " + saved.symbol,
        )
        val publisher = orderEventPublisher.getIfAvailable()
        publisher?.publishAfterCommit(requireNotNull(saved.id), userId)
        return withTrace(
            toOrderResponse(saved),
            DemoTraceFactory.forCreate(viaGateway(), saved.id, saved.status?.name),
        )
    }

    /**
     * 【職責】成交：Feign 風控 → 調帳／持倉 → ACCEPTED，並同步／發佈成交事件。
     * 【技巧】riskClient 固定打 :8082；Kafka publisher 以 ObjectProvider 可選。
     * 【概念】這是分散式 Demo 的關鍵路徑：order 編排、risk 決策、account 入帳可拆服務。
     *
     * @param userId 擁有者（禁止跨使用者成交）
     * @param orderId 訂單主鍵
     */
    @Audited(action = "ORDER_EXECUTE")
    fun execute(userId: Long, orderId: Long): OrderResponse {
        val order = orderRepository.findByIdAndUserId(orderId, userId)
            .orElseThrow { NotFoundException("order not found") }
        // 細節：狀態機 guard — 只有 PENDING 可成交，避免重送變成二次扣款
        if (order.status != OrderStatus.PENDING) {
            throw BusinessException("only PENDING can execute")
        }
        val account = accountRepository.findByUserId(userId)
            .orElseThrow { NotFoundException("account not found") }

        // 細節：把現金餘額一併送給 risk-service，由對方判斷名義金額是否可接受
        // 【技巧】跨模組 DTO 欄位以 `!!` 收斂為非空：對應 DB NOT NULL 欄位，等同 Java 版的自動拆箱前提
        val riskReq = RiskCheckRequest()
        riskReq.userId = userId
        riskReq.symbol = order.symbol!!
        riskReq.side = order.side!!.name
        riskReq.quantity = order.quantity!!
        riskReq.price = order.price!!
        riskReq.cashBalance = account.cashBalance!!
        val risk = riskClient.check(riskReq)
        if (!risk.allowed) {
            // 細節：風控拒絕仍落 REJECTED + 審計，方便前端／Demo 展示失敗路徑
            order.status = OrderStatus.REJECTED
            orderRepository.save(order)
            writeAudit(usernameOf(userId), "ORDER_REJECTED", "orders/$orderId", risk.reason)
            return withTrace(
                toOrderResponse(order),
                DemoTraceFactory.forExecute(
                    viaGateway(),
                    order.id,
                    order.status?.name,
                    false,
                    risk.reason,
                ),
            )
        }

        // 細節：名義金額 = 價格 × 數量；BUY 扣現金、SELL 加現金
        val notional = order.price!!.multiply(BigDecimal.valueOf(order.quantity!!.toLong()))
        if (order.side == OrderSide.BUY) {
            account.cashBalance = account.cashBalance!!.subtract(notional)
            accountRepository.save(account)
            upsertBuyPosition(userId, order)
        } else {
            val pos = positionRepository.findByUserIdAndSymbol(userId, order.symbol!!)
                .orElseThrow { BusinessException("no position to sell") }
            if (pos.quantity!! < order.quantity!!) {
                order.status = OrderStatus.REJECTED
                orderRepository.save(order)
                writeAudit(usernameOf(userId), "ORDER_REJECTED", "orders/$orderId", "insufficient position")
                return withTrace(
                    toOrderResponse(order),
                    DemoTraceFactory.forExecute(
                        viaGateway(),
                        order.id,
                        order.status?.name,
                        true,
                        "risk ok; rejected: insufficient position",
                    ),
                )
            }
            pos.quantity = pos.quantity!! - order.quantity!!
            positionRepository.save(pos)
            account.cashBalance = account.cashBalance!!.add(notional)
            accountRepository.save(account)
        }
        order.status = OrderStatus.ACCEPTED
        orderRepository.save(order)
        writeAudit(usernameOf(userId), "ORDER_ACCEPTED", "orders/$orderId", "executed $notional")

        val trade = TradeExecutedEvent(
            order.id!!,
            userId,
            order.symbol!!,
            order.side!!.name,
            order.quantity!!,
            order.price!!,
            notional,
        )
        // 細節：有啟用 Kafka 才發 trade-events；否則靠 Feign AccountSync 同步帳本服務
        val tradePublisher = tradeEventPublisher.getIfAvailable()
        tradePublisher?.publishAfterCommit(trade)
        accountSyncService.syncTrade(trade)
        return withTrace(
            toOrderResponse(order),
            DemoTraceFactory.forExecute(
                viaGateway(),
                order.id,
                order.status?.name,
                true,
                "notional within limit",
            ),
        )
    }

    /**
     * 【職責】取消尚未成交的 PENDING 訂單。
     * 【技巧】同樣用狀態 guard，避免取消已 ACCEPTED 的單。
     * 【概念】取消是使用者主動路徑；逾時取消則由 job-service 觸發。
     */
    fun cancel(userId: Long, orderId: Long): OrderResponse {
        val order = orderRepository.findByIdAndUserId(orderId, userId)
            .orElseThrow { NotFoundException("order not found") }
        if (order.status != OrderStatus.PENDING) {
            throw BusinessException("only PENDING can cancel")
        }
        order.status = OrderStatus.CANCELLED
        orderRepository.save(order)
        writeAudit(usernameOf(userId), "ORDER_CANCELLED", "orders/$orderId", "cancelled by user")
        return withTrace(
            toOrderResponse(order),
            DemoTraceFactory.forCancel(viaGateway(), order.id, order.status?.name),
        )
    }

    @Transactional(readOnly = true)
    fun get(userId: Long, orderId: Long): OrderResponse = toOrderResponse(
        orderRepository.findByIdAndUserId(orderId, userId)
            .orElseThrow { NotFoundException("order not found") },
    )

    /**
     * 【職責】訂單分頁列表；ADMIN 可看全部，USER 只看自己。
     * 【技巧】page／size 做邊界夾制，防止一次拉爆記憶體。
     * 【概念】伺服器端分頁是 Portal 大表的基本功。
     */
    @Transactional(readOnly = true)
    fun list(
        userId: Long,
        adminAll: Boolean,
        status: OrderStatus?,
        page: Int,
        size: Int,
    ): PageResponse<OrderResponse> {
        val safePage = maxOf(page, 0)
        val safeSize = minOf(maxOf(size, 1), 100)
        val pr = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"))
        val result = if (adminAll) {
            orderRepository.findByOptionalStatus(status, pr)
        } else {
            orderRepository.findByUserIdAndOptionalStatus(userId, status, pr)
        }
        val data = result.content.map { toOrderResponse(it) }
        return PageResponse.of(data, safePage, safeSize, result.totalElements)
    }

    @Transactional(readOnly = true)
    fun account(userId: Long): AccountResponse {
        val a = accountRepository.findByUserId(userId)
            .orElseThrow { NotFoundException("account not found") }
        return AccountResponse(a.userId, a.cashBalance, a.currency)
    }

    @Transactional(readOnly = true)
    fun positions(userId: Long): List<PositionResponse> =
        positionRepository.findByUserId(userId)
            .map { PositionResponse(it.symbol, it.quantity, it.avgPrice) }

    @Transactional(readOnly = true)
    fun auditLogs(page: Int, size: Int): PageResponse<AuditLogResponse> {
        val safePage = maxOf(page, 0)
        val safeSize = minOf(maxOf(size, 1), 100)
        val result = auditLogRepository.findAllByOrderByCreatedAtDesc(
            PageRequest.of(safePage, safeSize),
        )
        val data = result.content.map { toAudit(it) }
        return PageResponse.of(data, safePage, safeSize, result.totalElements)
    }

    @Transactional(readOnly = true)
    fun symbols(): List<Map<String, Any>> = listOf(
        mapOf("symbol" to "AAPL", "refPrice" to BigDecimal("150.00")),
        mapOf("symbol" to "TSLA", "refPrice" to BigDecimal("200.00")),
        mapOf("symbol" to "MSFT", "refPrice" to BigDecimal("300.00")),
    )

    /**
     * 【職責】買入後更新（或新建）持倉與加權平均成本。
     * 【技巧】avg = (舊成本 + 新成本) / 新數量，HALF_UP 到 4 位。
     * 【概念】均價是後續賣出損益估算的基礎（本 Demo 未做完整 PnL）。
     */
    private fun upsertBuyPosition(userId: Long, order: OrderEntity) {
        val pos = positionRepository.findByUserIdAndSymbol(userId, order.symbol!!)
            .orElseGet {
                val p = PositionEntity()
                p.userId = userId
                p.symbol = order.symbol
                p.quantity = 0
                p.avgPrice = BigDecimal.ZERO
                p
            }
        val newQty = pos.quantity!! + order.quantity!!
        // 細節：舊持倉成本 + 本次成交成本，再除以新數量
        val oldCost = pos.avgPrice!!.multiply(BigDecimal.valueOf(pos.quantity!!.toLong()))
        val addCost = order.price!!.multiply(BigDecimal.valueOf(order.quantity!!.toLong()))
        pos.quantity = newQty
        pos.avgPrice = oldCost.add(addCost).divide(BigDecimal.valueOf(newQty.toLong()), 4, RoundingMode.HALF_UP)
        positionRepository.save(pos)
    }

    private fun writeAudit(username: String?, action: String, resource: String, detail: String?) {
        val log = AuditLogEntity()
        log.username = username
        log.action = action
        log.resource = resource
        log.detail = detail
        auditLogRepository.save(log)
    }

    private fun requireUser(userId: Long): UserEntity =
        userRepository.findById(userId)
            .orElseThrow { NotFoundException("user not found") }

    private fun usernameOf(userId: Long): String? = requireUser(userId).username

    /**
     * 【職責】Entity → 訂單回應，並帶下單者帳號供前台／後台對帳。
     * 【技巧】帳號以 userId 查 users；找不到時降級 `user-{id}`，避免列表整頁失敗。
     * 【概念】ADMIN 看全站單時，username 才能把「別人的成交」與「本人餘額」分開講。
     */
    private fun toOrderResponse(e: OrderEntity): OrderResponse {
        val r = OrderResponse()
        r.id = e.id
        r.userId = e.userId
        r.username = displayUsername(e.userId)
        r.clientOrderId = e.clientOrderId
        r.symbol = e.symbol
        r.side = e.side
        r.quantity = e.quantity
        r.price = e.price
        r.status = e.status
        r.createdAt = e.createdAt
        return r
    }

    /**
     * 【職責】把 userId 轉成 Demo 可唸的帳號。
     * 【技巧】複用 [UserRepository.findById]，不另開批次查詢（本 Demo 分頁 ≤100）。
     * 【概念】列表對帳靠帳號字串，不靠記住 userId=1 是 trader1。
     */
    private fun displayUsername(userId: Long?): String {
        if (userId == null) {
            return ""
        }
        return userRepository.findById(userId).orElse(null)?.username ?: "user-$userId"
    }

    private fun withTrace(response: OrderResponse, trace: DemoTrace): OrderResponse {
        response.demoTrace = trace
        return response
    }

    /**
     * 【職責】判斷本次請求是否經 Gateway 轉發。
     * 【技巧】讀 [DemoGatewayHintFilter] 寫入的 request attribute；無 HTTP 上下文（單元測）則 false。
     * 【概念】viaGateway 只影響 demoTrace 展示，不改業務結果。
     */
    private fun viaGateway(): Boolean {
        val attrs = RequestContextHolder.getRequestAttributes()
        if (attrs is ServletRequestAttributes) {
            return attrs.request.getAttribute(DemoGatewayHintFilter.ATTR) == true
        }
        return false
    }

    private fun toAudit(e: AuditLogEntity): AuditLogResponse {
        val r = AuditLogResponse()
        r.id = e.id
        r.action = e.action
        r.resource = e.resource
        r.detail = e.detail
        r.username = e.username
        r.createdAt = e.createdAt
        return r
    }
}
