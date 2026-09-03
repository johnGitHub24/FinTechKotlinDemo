package com.fintech.demo.risk.application

import com.fasterxml.jackson.databind.ObjectMapper
import com.fintech.demo.common.dto.RiskCheckRequest
import com.fintech.demo.support.DemoTestFixtures
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigDecimal

/**
 * 【職責】覆蓋 RiskService 現金與名義金額風控規則（與 Fixture Case 成對）。
 * 【技巧】RISK-001 與 RISK-002 由 DemoTestFixtures 載入；另測 RISK-003 超額名目。
 *         `RiskCheckRequest` 全欄位皆有預設值，故此處可用無參建構子＋逐欄賦值。
 * 【概念】風控規則改動時，這裡是最快的迴歸網。
 */
class RiskServiceTest {

    private lateinit var riskService: RiskService

    @BeforeEach
    fun setUp() {
        riskService = RiskService(BigDecimal("50000"))
    }

    /**
     * CASE RISK-001：Given RISK-001-PASS When check Then allowed。
     */
    @Test
    fun RISK_001_buyWithinCash_shouldAllow() {
        val req = MAPPER.readValue(
            DemoTestFixtures.loadJson("risk", "RISK-001-PASS"), RiskCheckRequest::class.java
        )
        assertThat(riskService.check(req).allowed).isTrue()
    }

    /**
     * CASE RISK-002：Given RISK-002-REJECT When check Then reject。
     */
    @Test
    fun RISK_002_buyOverCash_shouldReject() {
        val req = MAPPER.readValue(
            DemoTestFixtures.loadJson("risk", "RISK-002-REJECT"), RiskCheckRequest::class.java
        )
        val resp = riskService.check(req)
        assertThat(resp.allowed).isFalse()
        assertThat(resp.reason).contains("insufficient cash")
    }

    /**
     * CASE RISK-003：Given 名義金額超過上限 When check Then reject（max）。
     */
    @Test
    fun RISK_003_overMaxNotional_shouldReject() {
        val req = request("BUY", 1000, "100", "1000000")
        val resp = riskService.check(req)
        assertThat(resp.allowed).isFalse()
        assertThat(resp.reason).contains("max")
    }

    private fun request(side: String, qty: Int, price: String, cash: String): RiskCheckRequest {
        val req = RiskCheckRequest()
        req.userId = 1L
        req.symbol = "AAPL"
        req.side = side
        req.quantity = qty
        req.price = BigDecimal(price)
        req.cashBalance = BigDecimal(cash)
        return req
    }

    companion object {
        private val MAPPER = ObjectMapper()
    }
}
