package com.fintech.demo.gateway.filter

import jakarta.servlet.FilterChain
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import kotlin.test.assertEquals

/**
 * 【職責】驗證 Gateway Demo 限流：通過與超限 429。
 * 【技巧】直接呼叫 filter，不啟動完整 Spring context。
 * 【概念】CASE GW-004／GW-005 與 Gateway HTTP 整合成對。
 */
class RateLimitWebFilterTest {

    private lateinit var filter: RateLimitWebFilter
    private lateinit var chain: FilterChain

    @BeforeEach
    fun setUp() {
        filter = RateLimitWebFilter(3)
        chain = mock()
    }

    /**
     * CASE GW-004：未超限請求放行。
     */
    @Test
    fun GW_004_underLimit_passesThrough() {
        val req = MockHttpServletRequest("GET", "/api/orders")
        req.remoteAddr = "10.0.0.1"
        val res = MockHttpServletResponse()

        filter.doFilter(req, res, chain)
        filter.doFilter(req, res, chain)

        verify(chain, times(2)).doFilter(req, res)
        assertEquals(200, res.status)
    }

    /**
     * CASE GW-005：超過每秒上限 → 429。
     */
    @Test
    fun GW_005_overLimit_returns429() {
        val req = MockHttpServletRequest("GET", "/api/orders")
        req.remoteAddr = "10.0.0.2"
        val res = MockHttpServletResponse()

        repeat(3) {
            filter.doFilter(req, res, chain)
        }
        val blocked = MockHttpServletResponse()
        filter.doFilter(req, blocked, chain)

        verify(chain, times(3)).doFilter(any(), any())
        verify(chain, never()).doFilter(req, blocked)
        assertEquals(429, blocked.status)
        assertEquals("1", blocked.getHeader("Retry-After"))
    }
}
