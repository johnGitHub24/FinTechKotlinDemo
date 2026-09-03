package com.fintech.demo.common.dto

import java.math.BigDecimal

/**
 * 【職責】同步 Feign 入帳請求，欄位對齊 `TradeExecutedEvent`。
 * 【技巧】`data class` + 全欄位 `var` 並帶預設值：等價於原本的 Lombok
 *         `@Data`／`@NoArgsConstructor`／`@AllArgsConstructor` —— 全參數皆有預設值時，
 *         Kotlin 會額外產生無參建構子，Jackson 可用「無參 + setter」路徑反序列化。
 * 【概念】為何是 `var` 而非 `val`？Request 在綁定／組裝階段需要可變；成交後的事件快照
 *         才用不可變（見 `TradeExecutedEvent`）。
 *         規則：Properties／API 回應／Kafka 事件 → 不可變；需逐步組裝的 Request → 可變。
 */
data class ApplyTradeRequest(
    var orderId: Long? = null,
    var userId: Long? = null,
    var symbol: String? = null,
    var side: String? = null,
    var quantity: Int = 0,
    var price: BigDecimal? = null,
    var notional: BigDecimal? = null
)
