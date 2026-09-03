package com.fintech.demo.account.security

import io.jsonwebtoken.Claims
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import javax.crypto.SecretKey

/**
 * 【職責】驗證 order-service 簽發的 JWT（同 secret），解析 username／uid。
 * 【技巧】優先讀 claim `uid`；缺省時以 username→userId 對照（trader1→1、admin→2）。
 *         Kotlin 無 multi-catch，`validateToken` 拆兩個 catch 分支以保持 Java 版的例外邊界。
 * 【概念】account 不簽發 token，只驗簽；跨 MS 共用 secret 是 Demo 簡化，正式應改 JWKS。
 */
@Component
class JwtTokenProvider(
    @Value("\${app.jwt.secret}") secret: String,
) {

    private val key: SecretKey = Keys.hmacShaKeyFor(secret.toByteArray(StandardCharsets.UTF_8))

    fun validateToken(token: String): Boolean =
        try {
            parse(token)
            true
        } catch (ex: JwtException) {
            log.debug("JWT invalid: {}", ex.message)
            false
        } catch (ex: IllegalArgumentException) {
            log.debug("JWT invalid: {}", ex.message)
            false
        }

    fun getUsername(token: String): String = parse(token).subject

    /**
     * 從 claim `uid` 取 userId；若無則 username fallback。
     */
    fun getUserId(token: String): Long {
        val claims = parse(token)
        when (val uid = claims["uid"]) {
            is Number -> return uid.toLong()
            is String -> if (uid.isNotBlank()) {
                return uid.toLong()
            }
        }
        val username = claims.subject
        return USERNAME_FALLBACK[username]
            ?: throw IllegalArgumentException("JWT missing uid claim for user: $username")
    }

    @Suppress("UNCHECKED_CAST")
    fun getRoles(token: String): List<String> {
        val roles = parse(token)["roles"]
        return if (roles is List<*>) roles as List<String> else emptyList()
    }

    private fun parse(token: String): Claims =
        Jwts.parser().verifyWith(key).build().parseSignedClaims(token).payload

    private companion object {

        private val log = LoggerFactory.getLogger(JwtTokenProvider::class.java)

        private val USERNAME_FALLBACK = mapOf(
            "trader1" to 1L,
            "admin" to 2L,
        )
    }
}
