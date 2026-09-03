package com.fintech.demo.order.api

import com.fintech.demo.common.dto.PageResponse
import com.fintech.demo.order.application.TradingService
import com.fintech.demo.order.domain.OrderStatus
import com.fintech.demo.order.dto.CreateOrderRequest
import com.fintech.demo.order.dto.OrderResponse
import com.fintech.demo.order.security.CurrentUserService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * 【職責】交易 API；身分來自 JWT（[CurrentUserService]）。
 * 【技巧】只做參數／驗證／HTTP 狀態；商業規則在 Service。
 * 【概念】薄 Controller 利於測試與替換傳輸層。
 */
@RestController
@RequestMapping("/api/orders")
class OrderController(
    private val tradingService: TradingService,
    private val currentUserService: CurrentUserService,
) {

    /** 【職責】下單。【技巧】`@Valid` 觸發 Bean Validation。【概念】201 Created 表示資源已建立。 */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody request: CreateOrderRequest): OrderResponse =
        tradingService.create(currentUserService.requireUserId(), request)

    /** 【職責】成交（會 Feign 呼叫 risk-service :8082）。【概念】這是跨服務編排的展示點。 */
    @PostMapping("/{id}/execute")
    fun execute(@PathVariable id: Long): OrderResponse =
        tradingService.execute(currentUserService.requireUserId(), id)

    /** 【職責】查單筆訂單（僅本人）。 */
    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): OrderResponse =
        tradingService.get(currentUserService.requireUserId(), id)

    /** 【職責】訂單分頁；ADMIN 看全部。【技巧】status／page／size 皆為 query 參數。 */
    @GetMapping
    fun list(
        @RequestParam(required = false) status: OrderStatus?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int,
    ): PageResponse<OrderResponse> = tradingService.list(
        currentUserService.requireUserId(),
        currentUserService.isAdmin(),
        status,
        page,
        size,
    )

    /** 【職責】取消 PENDING 訂單。 */
    @DeleteMapping("/{id}")
    fun cancel(@PathVariable id: Long): OrderResponse =
        tradingService.cancel(currentUserService.requireUserId(), id)
}
