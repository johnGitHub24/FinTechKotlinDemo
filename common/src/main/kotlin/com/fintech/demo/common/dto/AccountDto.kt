package com.fintech.demo.common.dto

import java.math.BigDecimal

/**
 * 【職責】帳戶餘額對外 DTO（account-service ↔ gateway／Feign）。
 * 【技巧】Kotlin `data class`（原 Java `record` 的等價寫法）：自動產生 `userId`／`cashBalance`／
 *         `currency` 的 getter、equals／hashCode／toString／copy，免手寫存取子。
 * 【概念】為何全用 `val`？跨服務契約／API 回應屬「組裝後不可變」快照，不應再被改寫。
 *         對照：JPA Entity、需逐步 setter 組裝的 Request → 一般 class + `var`。
 * 【邊界】欄位維持可為 null，與原 Java 包裝型別語意一致（缺欄位時得到 null 而非拋例外）。
 */
data class AccountDto(
    val userId: Long?,
    val cashBalance: BigDecimal?,
    val currency: String?
)
