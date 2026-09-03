package com.fintech.demo.common.dto

import java.math.BigDecimal

/**
 * 【職責】持倉對外 DTO（symbol／數量／均價）。
 * 【技巧】`data class`：自動 getter／equals／hashCode；Jackson 以 property 名序列化，
 *         輸出欄位名與原 Java `record` 完全相同。
 * 【概念】為何不可變？持倉快照是契約／回應載體；avgPrice 不應在傳輸途中被就地修改。
 *         對照：需 setter 組裝的 Request → 一般 class + `var`。
 * 【邊界】欄位維持可為 null，與原 Java 包裝型別語意一致。
 */
data class PositionDto(
    val symbol: String?,
    val quantity: Int?,
    val avgPrice: BigDecimal?
)
