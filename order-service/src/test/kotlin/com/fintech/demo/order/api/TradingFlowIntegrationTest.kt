package com.fintech.demo.order.api

import com.fasterxml.jackson.databind.ObjectMapper
import com.fintech.demo.common.dto.RiskCheckResponse
import com.fintech.demo.order.client.AccountClient
import com.fintech.demo.order.client.RiskClient
import com.fintech.demo.order.config.DemoDataSeeder
import com.fintech.demo.order.infrastructure.AccountRepository
import com.fintech.demo.order.infrastructure.AuditLogRepository
import com.fintech.demo.order.infrastructure.OrderRepository
import com.fintech.demo.order.infrastructure.PositionRepository
import com.fintech.demo.order.infrastructure.UserRepository
import com.fintech.demo.order.security.JwtTokenProvider
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

/**
 * 【職責】驗證種子資料、JWT 授權與交易 API 的端對端流程。
 * 【技巧】套件 `/api/` 讓成對掃描歸入整合層；外部 Client 以 MockBean 隔離。
 * 【概念】整合測試保護交易歷程、帳戶餘額與持倉在 API 操作後的一致性。
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TradingFlowIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var accountRepository: AccountRepository

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var positionRepository: PositionRepository

    @Autowired
    private lateinit var auditLogRepository: AuditLogRepository

    @Autowired
    private lateinit var tokenProvider: JwtTokenProvider

    @MockBean
    private lateinit var riskClient: RiskClient

    @MockBean
    private lateinit var accountClient: AccountClient

    private lateinit var traderToken: String
    private lateinit var adminToken: String

    @BeforeEach
    fun setUp() {
        val trader = userRepository.findByUsername(DemoDataSeeder.TRADER1).orElseThrow()
        val admin = userRepository.findByUsername(DemoDataSeeder.ADMIN).orElseThrow()
        traderToken = tokenProvider.generateToken(trader.username!!, trader.id, listOf("ROLE_USER"))
        adminToken = tokenProvider.generateToken(admin.username!!, admin.id, listOf("ROLE_ADMIN"))
        whenever(riskClient.check(any())).thenReturn(RiskCheckResponse.ok())
    }

    /**
     * CASE FLOW-001：Given 種子資料已建立，When 查詢各 Repository，Then 資料關聯完整。
     */
    @Test
    fun FLOW_001_seedData_shouldLinkAllTables() {
        val trader = userRepository.findByUsername(DemoDataSeeder.TRADER1).orElseThrow()
        assertThat(accountRepository.findByUserId(trader.id!!).orElseThrow().cashBalance!!)
            .isGreaterThan(BigDecimal.ZERO)
        assertThat(orderRepository.findAll()).hasSizeGreaterThanOrEqualTo(4)
        assertThat(positionRepository.findByUserIdAndSymbol(trader.id!!, "AAPL").orElseThrow().quantity!!)
            .isGreaterThanOrEqualTo(100)
        assertThat(auditLogRepository.count()).isGreaterThanOrEqualTo(4L)
    }

    /**
     * CASE FLOW-002：Given 未帶 JWT，When 存取受保護帳戶 API，Then 回應 401 Unauthorized。
     */
    @Test
    fun FLOW_002_withoutToken_shouldGet401() {
        mockMvc.perform(get("/api/accounts/me"))
            .andExpect(status().isUnauthorized())
    }

    /**
     * CASE FLOW-003：Given USER 與 ADMIN Token，When 查詢稽核 API，Then 僅 ADMIN 可取得資料。
     */
    @Test
    fun FLOW_003_userCannotAccessAudit_adminCan() {
        mockMvc.perform(get("/api/audit-logs").header("Authorization", bearer(traderToken)))
            .andExpect(status().isForbidden())
        mockMvc.perform(get("/api/audit-logs").header("Authorization", bearer(adminToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray())
    }

    /**
     * CASE FLOW-004：Given 已登入種子交易者，When 查詢入口 API，Then 回傳帳戶、持倉、訂單與市場資料。
     */
    @Test
    fun FLOW_004_portalApis_shouldReflectSeededTrader() {
        mockMvc.perform(get("/api/accounts/me").header("Authorization", bearer(traderToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cashBalance").value(Matchers.greaterThan(0.0)))

        mockMvc.perform(get("/api/positions").header("Authorization", bearer(traderToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].symbol").value("AAPL"))

        mockMvc.perform(get("/api/orders").header("Authorization", bearer(traderToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray())

        mockMvc.perform(get("/api/market/symbols").header("Authorization", bearer(traderToken)))
            .andExpect(status().isOk())
    }

    /**
     * CASE FLOW-005：Given 風控核准的買單，When 建單並執行，Then 訂單、餘額與持倉同步更新。
     */
    @Test
    fun FLOW_005_createExecute_shouldUpdateHistoryBalancePosition() {
        val before = accountRepository.findByUserId(
            userRepository.findByUsername(DemoDataSeeder.TRADER1).orElseThrow().id!!,
        ).orElseThrow().cashBalance!!

        val body = """
            {
              "clientOrderId": "IT-BUY-%d",
              "symbol": "MSFT",
              "side": "BUY",
              "quantity": 1,
              "price": 300.00
            }
        """.trimIndent().format(System.nanoTime())

        val created = mockMvc.perform(
            post("/api/orders")
                .header("Authorization", bearer(traderToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.demoTrace.action").value("CREATE_ORDER"))
            .andReturn()

        val orderId = objectMapper.readTree(created.response.contentAsString).get("id").asLong()

        mockMvc.perform(
            post("/api/orders/{id}/execute", orderId)
                .header("Authorization", bearer(traderToken)),
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACCEPTED"))
            .andExpect(jsonPath("$.demoTrace.action").value("EXECUTE"))

        mockMvc.perform(get("/api/accounts/me").header("Authorization", bearer(traderToken)))
            .andExpect(status().isOk())
            .andExpect(
                jsonPath("$.cashBalance")
                    .value(before.subtract(BigDecimal("300.00")).toDouble()),
            )

        mockMvc.perform(get("/api/positions").header("Authorization", bearer(traderToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.symbol=='MSFT')].quantity").value(Matchers.hasItem(1)))
    }

    /**
     * CASE FLOW-006：Given 新建待處理訂單，When 取消訂單，Then 歷程保存 CANCELLED 狀態。
     */
    @Test
    fun FLOW_006_cancelPending_shouldAppearInHistory() {
        val body = """
            {
              "clientOrderId": "IT-CXL-%d",
              "symbol": "TSLA",
              "side": "BUY",
              "quantity": 1,
              "price": 200.00
            }
        """.trimIndent().format(System.nanoTime())

        val created = mockMvc.perform(
            post("/api/orders")
                .header("Authorization", bearer(traderToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body),
        )
            .andExpect(status().isCreated())
            .andReturn()
        val orderId = objectMapper.readTree(created.response.contentAsString).get("id").asLong()

        mockMvc.perform(delete("/api/orders/{id}", orderId).header("Authorization", bearer(traderToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"))
    }

    /**
     * CASE FLOW-007：Given 已授權管理者，When 查詢訂單列表，Then 可取得全體訂單且含擁有者帳號。
     */
    @Test
    fun FLOW_007_adminList_shouldSeeAllOrders() {
        mockMvc.perform(get("/api/orders").header("Authorization", bearer(adminToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.meta.total").value(Matchers.greaterThanOrEqualTo(4)))
            .andExpect(
                jsonPath("$.data[?(@.symbol=='AAPL' && @.side=='BUY')].username")
                    .value(Matchers.hasItem("trader1")),
            )
            .andExpect(
                jsonPath("$.data[?(@.symbol=='MSFT')].username")
                    .value(Matchers.hasItem("admin")),
            )
    }

    private fun bearer(token: String): String = "Bearer $token"
}
