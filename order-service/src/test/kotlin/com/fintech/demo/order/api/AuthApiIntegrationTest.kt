package com.fintech.demo.order.api

import com.fintech.demo.order.support.OrderIntegrationTestBase
import com.fintech.demo.support.DemoTestFixtures
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/**
 * 【職責】Auth HTTP 整合測試：登入成功／錯誤密碼／缺欄位。
 * 【技巧】MockMvc + DemoTestFixtures JSON。
 * 【概念】Case ID 與單元 AuthServiceTest／LoginRequestValidationTest 成對。
 */
class AuthApiIntegrationTest : OrderIntegrationTestBase() {

    /**
     * CASE AUTH-001：Given 合法帳密 fixture，When POST /api/auth/login，Then 200 + token。
     */
    @Test
    fun AUTH_001_login_returnsToken() {
        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(DemoTestFixtures.loadJson("auth", "AUTH-001-SUCCESS")),
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isString())
            .andExpect(jsonPath("$.username").value("trader1"))
    }

    /**
     * CASE AUTH-002：Given 錯誤密碼 fixture，When 登入，Then 401。
     */
    @Test
    fun AUTH_002_badCredentials_returns401() {
        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(DemoTestFixtures.loadJson("auth", "AUTH-002-BAD_CREDENTIALS")),
        )
            .andExpect(status().isUnauthorized())
    }

    /**
     * CASE AUTH-003：Given 缺必填 fixture，When 登入，Then 400。
     */
    @Test
    fun AUTH_003_missingRequired_returns400() {
        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(DemoTestFixtures.loadJson("auth", "AUTH-003-MISSING_REQUIRED")),
        )
            .andExpect(status().isBadRequest())
    }
}
