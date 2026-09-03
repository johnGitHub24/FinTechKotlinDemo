package com.fintech.demo.common.dto

/**
 * 【職責】風控檢查結果。
 * 【技巧】`data class` + `companion object` 靜態工廠 `ok()`／`reject()`；`@JvmStatic`
 *         保留 Java 端 `RiskCheckResponse.ok()` 的呼叫寫法。布林欄位 getter 為
 *         `getAllowed()`，JSON 欄位名維持 `allowed`。
 * 【概念】為何不可變？決策結果是值物件（契約／回應），組裝後不應被改寫。
 *         對照：[RiskCheckRequest] 需 setter 組裝 → 可變。
 */
data class RiskCheckResponse(val allowed: Boolean, val reason: String) {

    companion object {

        /** 【職責】風控通過的標準結果。 */
        @JvmStatic
        fun ok(): RiskCheckResponse = RiskCheckResponse(true, "OK")

        /** 【職責】帶拒絕原因的風控結果。 */
        @JvmStatic
        fun reject(reason: String): RiskCheckResponse = RiskCheckResponse(false, reason)
    }
}
