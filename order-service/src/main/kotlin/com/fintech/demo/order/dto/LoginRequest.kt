package com.fintech.demo.order.dto

import jakarta.validation.constraints.NotBlank

/**
 * 【職責】登入請求：username／password。
 * 【技巧】一般 class + `var`（非 data class）：Jackson 綁定與測試需無參建構＋可寫屬性；
 *         `@field:NotBlank` 把驗證註解貼到欄位（與 Java 版一致）擋空字串。
 * 【概念】為何不用 data class？Request 需可變綁定；登入成功後的不可變結果見 [LoginResponse]。
 */
class LoginRequest {

    @field:NotBlank
    var username: String? = null

    @field:NotBlank
    var password: String? = null
}
