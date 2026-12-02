package com.fintech.demo.account.api

import com.fintech.demo.support.DemoTestFixtures
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.nio.charset.StandardCharsets
import java.util.Date

/**
 * 【職責】帳戶 API 整合測試（Fixture 文件對照 ACCOUNT Case）。
 * 【技巧】JWT 含 uid；套件 `/api/` 讓成對掃描歸入整合層。
 * 【概念】與單元 AccountLedger／JwtTokenProvider 成對，保護 /api/accounts/me。
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
class AccountApiIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    /**
     * CASE ACCOUNT-002：無 Token → 401（對照 ACCOUNT-002-UNAUTHORIZED fixture 註記）。
     */
    @Test
    fun ACCOUNT_002_withoutToken_shouldUnauthorized() {
        DemoTestFixtures.loadJson("account", "ACCOUNT-002-UNAUTHORIZED")
        mockMvc.perform(get("/api/accounts/me"))
            .andExpect(status().isUnauthorized())
    }

    /**
     * CASE ACCOUNT-001：有效 JWT → 種子帳戶（對照 ACCOUNT-001-SUCCESS）。
     */
    @Test
    fun ACCOUNT_001_withJwt_shouldReturnSeedAccount() {
        DemoTestFixtures.loadJson("account", "ACCOUNT-001-SUCCESS")
        val token = tokenWithUid("trader1", 1L, listOf("ROLE_USER"))
        mockMvc.perform(
            get("/api/accounts/me")
                .header("Authorization", "Bearer $token")
                .accept(MediaType.APPLICATION_JSON),
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("\$.userId").value(1))
            .andExpect(jsonPath("\$.cashBalance").value(85000.0))
    }

    /**
     * CASE LEDGER-004：有效 JWT → 持倉列表含 AAPL。
     */
    @Test
    fun LEDGER_004_positions_shouldReturnSeedAapl() {
        val token = tokenWithUid("trader1", 1L, listOf("ROLE_USER"))
        mockMvc.perform(
            get("/api/positions")
                .header("Authorization", "Bearer $token")
                .accept(MediaType.APPLICATION_JSON),
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("\$[0].symbol").value("AAPL"))
    }

    private fun tokenWithUid(username: String, uid: Long, roles: List<String>): String {
        val key = Keys.hmacShaKeyFor(SECRET.toByteArray(StandardCharsets.UTF_8))
        val now = Date()
        return Jwts.builder()
            .subject(username)
            .claim("roles", roles)
            .claim("uid", uid)
            .issuedAt(now)
            .expiration(Date(now.time + 3_600_000))
            .signWith(key)
            .compact()
    }

    private companion object {
        /** D 級測試假值：須與根 build.gradle testEnv.APP_JWT_SECRET 相同（簽出的 JWT 才會被 account-service 驗證通過）。 */
        private const val SECRET = "test-only-jwt-secret-0123456789abcdefghij"
    }
}
