package com.fintech.demo.order.dto

import com.fintech.demo.order.domain.OrderSide
import com.fintech.demo.order.domain.OrderStatus
import java.math.BigDecimal
import java.time.Instant

/**
 * 【職責】訂單回應 DTO。
 * 【技巧】一般 class + `var`（非 data class）：Service 從 Entity 逐欄映射（教學上較直觀）。
 * 【概念】此處保留可變映射風格；若欄位固定且一次建構，可改 data class。Entity 本身必須一般 class（JPA）。
 */
class OrderResponse {

    var id: Long? = null

    var userId: Long? = null

    /** 下單者帳號（ADMIN 全站列表用來對帳，避免誤當成登入者本人）。 */
    var username: String? = null

    var clientOrderId: String? = null

    var symbol: String? = null

    var side: OrderSide? = null

    var quantity: Int? = null

    var price: BigDecimal? = null

    var status: OrderStatus? = null

    var createdAt: Instant? = null

    /** 可選：展演用過程追蹤（誰／做什麼／狀態）。 */
    var demoTrace: DemoTrace? = null
}
