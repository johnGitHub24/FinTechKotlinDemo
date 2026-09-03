package com.fintech.demo.order.dto

import com.fintech.demo.order.domain.OrderSide
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import java.math.BigDecimal

/**
 * 【職責】下單請求 DTO。
 * 【技巧】一般 class + `var`（非 data class）：Jackson／測試以屬性賦值逐步組裝；
 *         Bean Validation 以 `@field:` 貼在欄位上（等同 Java 版的欄位註解）擋非法輸入。
 * 【概念】為何不用 data class？Request 綁定階段需要可變；不可變訂單回應可另用 data class 或本類映射後再輸出。
 *         規則：Properties／回應／Kafka 事件 → data class；Entity／需可寫屬性的 Request → 一般 class + var。
 */
class CreateOrderRequest {

    @field:NotBlank
    var clientOrderId: String? = null

    @field:NotBlank
    var symbol: String? = null

    @field:NotNull
    var side: OrderSide? = null

    @field:NotNull
    @field:Min(1)
    var quantity: Int? = null

    @field:NotNull
    @field:DecimalMin("0.01")
    var price: BigDecimal? = null
}
