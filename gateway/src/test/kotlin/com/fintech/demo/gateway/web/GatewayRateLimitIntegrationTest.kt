package com.fintech.demo.gateway.web

import com.fintech.demo.gateway.filter.RateLimitWebFilter
import jakarta.servlet.FilterChain
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.context.TestPropertySource
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * 【職責】Gateway 限流 Spring 整合：注入正式 Filter bean＋測試組態。
 * 【技巧】不走下游 HTTP 代理（本機無 order-service）；直接打 Filter。
 * 【概念】與 RateLimitWebFilterTest 的 GW-004／GW-005 成對；閾值來自 TestPropertySource。
 */
@Tag("integration")
@SpringBootTest
@TestPropertySource(properties = ["fintech.gateway.rate-limit.per-second=3"])
class GatewayRateLimitIntegrationTest {

    @Autowired
    private lateinit var filter: RateLimitWebFilter

    /**
     * CASE GW-004：未超限請求放行（非 429）。
     */
    @Test
    fun GW_004_underLimit_doesNotReturn429() {
        val req = MockHttpServletRequest("GET", "/api/orders")
        req.addHeader("X-Forwarded-For", "10.0.4.1")
        val res = MockHttpServletResponse()
        val chain: FilterChain = mock()

        filter.doFilter(req, res, chain)

        verify(chain, times(1)).doFilter(req, res)
        assertNotEquals(429, res.status)
    }

    /**
     * CASE GW-005：超過每秒上限 → 429 + Retry-After。
     */
    @Test
    fun GW_005_overLimit_returns429() {
        val chain: FilterChain = mock()
        repeat(3) {
            val req = MockHttpServletRequest("GET", "/api/orders")
            req.addHeader("X-Forwarded-For", "10.0.5.2")
            filter.doFilter(req, MockHttpServletResponse(), chain)
        }
        val blockedReq = MockHttpServletRequest("GET", "/api/orders")
        blockedReq.addHeader("X-Forwarded-For", "10.0.5.2")
        val blocked = MockHttpServletResponse()
        filter.doFilter(blockedReq, blocked, chain)

        assertEquals(429, blocked.status)
        assertEquals("1", blocked.getHeader("Retry-After"))
    }
}
