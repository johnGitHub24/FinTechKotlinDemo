package com.fintech.demo.order.dto

/**
 * 【職責】登入成功回應：JWT、使用者與角色。
 * 【技巧】Kotlin `data class`；三參次要建構子委派全參建構子，預設 `tokenType=Bearer`。
 * 【概念】為何用 data class？登入結果是一次性發行的不可變契約；之後靠 JWT，伺服器不需 session。
 *         對照：[LoginRequest] 需 Jackson 可寫屬性 → 一般 class + var。
 */
data class LoginResponse(
    val token: String,
    val tokenType: String,
    val username: String,
    val roles: List<String>,
) {

    /** 【技巧】次要建構子委派全參建構子，補上固定 tokenType。 */
    constructor(token: String, username: String, roles: List<String>) :
        this(token, "Bearer", username, roles)
}
