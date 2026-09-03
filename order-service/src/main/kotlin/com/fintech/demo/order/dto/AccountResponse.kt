package com.fintech.demo.order.dto

import java.math.BigDecimal

/**
 * 【職責】帳戶餘額查詢回應。
 * 【技巧】Kotlin `data class`（等價 Java `record`）：免手寫 getter／setter；與 Entity 分離。
 * 【概念】為何用 data class？API 回應是對外不可變契約快照。Entity 可變（JPA）→ 一般 class + var。
 */
data class AccountResponse(
    val userId: Long?,
    val cashBalance: BigDecimal?,
    val currency: String?,
)
