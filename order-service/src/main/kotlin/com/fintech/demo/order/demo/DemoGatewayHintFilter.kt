package com.fintech.demo.order.demo

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

/**
 * 【職責】讀取 Gateway 轉發標記，供 TradingService 組 demoTrace。
 * 【技巧】header `X-Demo-Via-Gateway: 1` → request attribute。
 * 【概念】讓 PROCESS FLOW 能顯示「有沒有經過 Gateway」。
 */
@Component
class DemoGatewayHintFilter : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val via = "1" == request.getHeader(HEADER)
        request.setAttribute(ATTR, via)
        filterChain.doFilter(request, response)
    }

    companion object {
        const val HEADER = "X-Demo-Via-Gateway"
        const val ATTR = "demo.viaGateway"
    }
}
