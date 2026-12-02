package com.fintech.demo.order.security

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * 【職責】驗證 JWT 的簽發、驗證與角色 Claim 解析。
 * 【技巧】以固定測試密鑰執行 token round-trip，避免依賴 Spring ApplicationContext。
 * 【概念】Token 必須能被驗簽並安全讀回授權資訊，無效格式則不可通過驗證。
 */
class JwtTokenProviderTest {

    /**
     * CASE JWT-001：Given 有效使用者、識別與角色，When 簽發再驗證 JWT，Then 可讀回正確 Claim。
     */
    @Test
    fun JWT_001_generateAndValidate_roundTrip() {
        val provider = JwtTokenProvider(SECRET, 3_600_000L)
        val token = provider.generateToken("trader1", 1L, listOf("ROLE_USER"))
        assertThat(provider.validateToken(token)).isTrue()
        assertThat(provider.getUsername(token)).isEqualTo("trader1")
        assertThat(provider.getRoles(token)).contains("ROLE_USER")
    }

    /**
     * CASE JWT-002：Given 格式無效的字串，When 驗證 JWT，Then 回傳 false。
     * 與整合層 Bearer not.a.jwt → 401 成對。
     */
    @Test
    fun JWT_002_invalidToken_shouldFailValidation() {
        val provider = JwtTokenProvider(SECRET, 3_600_000L)
        assertThat(provider.validateToken("not.a.jwt")).isFalse()
    }

    /**
     * CASE SEC-001：空白 Token 不可通過驗證（對應 HTTP 401）。
     * CASE FLOW-002：未帶 JWT 的拒絕與整合層同一契約。
     */
    @Test
    fun SEC_001_FLOW_002_blankToken_isInvalid() {
        val provider = JwtTokenProvider(SECRET, 3_600_000L)
        assertThat(provider.validateToken("")).isFalse()
        assertThat(provider.validateToken(null)).isFalse()
    }

    companion object {
        private const val SECRET = "test-only-jwt-secret-0123456789abcdefghij"
    }
}
