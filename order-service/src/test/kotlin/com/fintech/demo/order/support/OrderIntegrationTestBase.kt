package com.fintech.demo.order.support

import com.fasterxml.jackson.databind.ObjectMapper
import com.fintech.demo.order.client.AccountClient
import com.fintech.demo.order.client.RiskClient
import org.junit.jupiter.api.Tag
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional

/**
 * 【職責】order-service 整合測試基底：完整 Spring Boot + MockMvc；外部 Feign 以 MockBean 隔離。
 * 【技巧】`@Tag("integration")`；子類專注 CASE；提供 login／bearer 輔助。
 *         `protected lateinit var` 對應 Java 的 protected 欄位注入，子類可直接使用。
 * 【概念】對齊 TradingCRUD IntegrationTestBase；契約測與單元 Case ID 成對。
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
abstract class OrderIntegrationTestBase {

    @Autowired
    protected lateinit var mockMvc: MockMvc

    @Autowired
    protected lateinit var objectMapper: ObjectMapper

    @MockBean
    protected lateinit var riskClient: RiskClient

    @MockBean
    protected lateinit var accountClient: AccountClient

    /**
     * 【職責】以 JSON 登入並取回 JWT 字串。
     * 【技巧】直接讀 `token` 欄位，避免各子類重複解析。
     */
    protected fun loginAndGetToken(jsonBody: String): String {
        val body = mockMvc.perform(
            post("/api/auth/login")
                .contentType("application/json")
                .content(jsonBody),
        )
            .andExpect(status().isOk())
            .andReturn().response.contentAsString
        return objectMapper.readTree(body).get("token").asText()
    }

    /** 【職責】組出 Authorization 標頭值。 */
    protected fun bearer(token: String): String = "Bearer $token"
}
