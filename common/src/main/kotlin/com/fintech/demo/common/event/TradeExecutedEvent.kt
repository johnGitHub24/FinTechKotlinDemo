package com.fintech.demo.common.event

import java.math.BigDecimal

/**
 * 【職責】Kafka trade-events：成交後通知 account-service 入帳。
 * 【技巧】`data class`；side 用 String（BUY／SELL）跨服務序列化，不綁 order enum。
 * 【概念】為何不可變？成交事件是帳本輸入依據，屬「事件契約」——改寫欄位等於竄改帳務。
 *         對照：JPA Entity、需 setter 的 Request → 一般 class + `var`。
 */
data class TradeExecutedEvent(
    val orderId: Long?,
    val userId: Long?,
    val symbol: String?,
    /** BUY 或 SELL */
    val side: String?,
    val quantity: Int,
    val price: BigDecimal?,
    val notional: BigDecimal?
)
