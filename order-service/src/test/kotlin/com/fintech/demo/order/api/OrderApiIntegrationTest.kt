package com.fintech.demo.order.api

import com.fintech.demo.common.dto.RiskCheckResponse
import com.fintech.demo.order.support.OrderIntegrationTestBase
import com.fintech.demo.support.DemoTestFixtures
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

/**
 * 【職責】訂單 API 整合測試：Happy／驗證失敗／未授權／成交／取消（Fixture 驅動）。
 * 【技巧】DemoTestFixtures；風控 Mock 預設通過，ORDER-006 再改為拒絕。
 * 【概念】對齊單元 Case：ORDER-001 到 ORDER-008、SEC-001、JWT-001、JWT-002。
 */
class OrderApiIntegrationTest : OrderIntegrationTestBase() {

    private lateinit var traderToken: String

    @BeforeEach
    fun setUp() {
        whenever(riskClient.check(any())).thenReturn(RiskCheckResponse.ok())
        traderToken = loginAndGetToken(DemoTestFixtures.loadJson("auth", "AUTH-001-SUCCESS"))
    }

    /**
     * CASE ORDER-001：Given 合法下單 fixture，When POST /api/orders，Then 201 PENDING。
     */
    @Test
    fun ORDER_001_create_returns201() {
        val body = DemoTestFixtures.loadJson("order", "ORDER-001-SUCCESS")
            .replace("fixture-order-001", "fixture-order-" + System.nanoTime())
        mockMvc.perform(
            post("/api/orders")
                .header("Authorization", bearer(traderToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.symbol").value("AAPL"))
            .andExpect(jsonPath("$.username").value("trader1"))
    }

    /**
     * CASE ORDER-003：Given 缺必填 fixture，When 下單，Then 400。
     */
    @Test
    fun ORDER_003_missingRequired_returns400() {
        mockMvc.perform(
            post("/api/orders")
                .header("Authorization", bearer(traderToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(DemoTestFixtures.loadJson("order", "ORDER-003-MISSING_REQUIRED")),
        )
            .andExpect(status().isBadRequest())
    }

    /**
     * CASE ORDER-004：Given quantity 非法 fixture，When 下單，Then 400。
     */
    @Test
    fun ORDER_004_invalidQuantity_returns400() {
        mockMvc.perform(
            post("/api/orders")
                .header("Authorization", bearer(traderToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(DemoTestFixtures.loadJson("order", "ORDER-004-INVALID_FORMAT")),
        )
            .andExpect(status().isBadRequest())
    }

    /**
     * CASE SEC-001：Given 無 Token，When 存取訂單列表，Then 401。
     */
    @Test
    fun SEC_001_withoutToken_returns401() {
        mockMvc.perform(get("/api/orders"))
            .andExpect(status().isUnauthorized())
    }

    /**
     * CASE ORDER-008：Given 已登入，When 查詢分頁列表，Then meta 結構正確。
     */
    @Test
    fun ORDER_008_list_returnsPagedMeta() {
        mockMvc.perform(
            get("/api/orders?page=0&size=10")
                .header("Authorization", bearer(traderToken)),
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray())
            .andExpect(jsonPath("$.meta.page").value(0))
            .andExpect(jsonPath("$.meta.size").value(10))
            .andExpect(jsonPath("$.data[0].username").value("trader1"))
    }

    /**
     * CASE ORDER-002：Given 同一 clientOrderId 送兩次，When 第二次下單，Then 422。
     */
    @Test
    fun ORDER_002_duplicateClientOrderId_returns422() {
        val id = "dup-" + System.nanoTime()
        val body = DemoTestFixtures.loadJson("order", "ORDER-001-SUCCESS")
            .replace("fixture-order-001", id)
        mockMvc.perform(
            post("/api/orders")
                .header("Authorization", bearer(traderToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        )
            .andExpect(status().isCreated())
        mockMvc.perform(
            post("/api/orders")
                .header("Authorization", bearer(traderToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        )
            .andExpect(status().isUnprocessableEntity())
    }

    /**
     * CASE ORDER-005：Given 風控通過，When 執行訂單，Then ACCEPTED。
     */
    @Test
    fun ORDER_005_execute_whenRiskAllows_returnsAccepted() {
        val orderId = createPending("exec-ok-" + System.nanoTime())
        mockMvc.perform(
            post("/api/orders/{id}/execute", orderId)
                .header("Authorization", bearer(traderToken)),
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACCEPTED"))
    }

    /**
     * CASE ORDER-006：Given 風控拒絕，When 執行訂單，Then REJECTED。
     */
    @Test
    fun ORDER_006_execute_whenRiskRejects_returnsRejected() {
        whenever(riskClient.check(any())).thenReturn(RiskCheckResponse.reject("notional exceeds max"))
        val orderId = createPending("exec-rej-" + System.nanoTime())
        mockMvc.perform(
            post("/api/orders/{id}/execute", orderId)
                .header("Authorization", bearer(traderToken)),
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"))
    }

    /**
     * CASE ORDER-007：Given PENDING 訂單，When 取消，Then CANCELLED。
     */
    @Test
    fun ORDER_007_cancelPending_returnsCancelled() {
        val orderId = createPending("cxl-" + System.nanoTime())
        mockMvc.perform(
            delete("/api/orders/{id}", orderId)
                .header("Authorization", bearer(traderToken)),
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"))
    }

    /**
     * CASE JWT-001：Given 有效 Token，When 讀取訂單列表，Then 200。
     */
    @Test
    fun JWT_001_validToken_canListOrders() {
        mockMvc.perform(
            get("/api/orders")
                .header("Authorization", bearer(traderToken)),
        )
            .andExpect(status().isOk())
    }

    /**
     * CASE JWT-002：Given 格式無效 Token，When 讀取訂單列表，Then 401。
     */
    @Test
    fun JWT_002_malformedToken_returns401() {
        mockMvc.perform(
            get("/api/orders")
                .header("Authorization", "Bearer not.a.jwt"),
        )
            .andExpect(status().isUnauthorized())
    }

    private fun createPending(clientOrderId: String): Long {
        val body = DemoTestFixtures.loadJson("order", "ORDER-001-SUCCESS")
            .replace("fixture-order-001", clientOrderId)
        val json = mockMvc.perform(
            post("/api/orders")
                .header("Authorization", bearer(traderToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        )
            .andExpect(status().isCreated())
            .andReturn().response.contentAsString
        return objectMapper.readTree(json).get("id").asLong()
    }
}
