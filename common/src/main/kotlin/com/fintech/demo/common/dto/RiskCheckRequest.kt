package com.fintech.demo.common.dto

import java.math.BigDecimal

/**
 * 【職責】風控檢查請求（order → risk）。
 * 【技巧】`data class` + 全欄位 `var` 並帶預設值（取代 Lombok `@Data`）：Kotlin 會補上無參
 *         建構子，讓 Feign／測試／Service 能以「先 new 再逐步賦值」的方式組裝。
 * 【概念】為何可變？Request 在綁定／組裝階段需要改欄位；不可變的檢查結果見 [RiskCheckResponse]。
 *         規則：Properties／API 回應／Kafka 事件 → 不可變；需逐步組裝的 Request → 可變。
 */
data class RiskCheckRequest(
    var userId: Long? = null,
    var symbol: String? = null,
    var side: String? = null,
    var quantity: Int? = null,
    var price: BigDecimal? = null,
    var cashBalance: BigDecimal? = null
)
