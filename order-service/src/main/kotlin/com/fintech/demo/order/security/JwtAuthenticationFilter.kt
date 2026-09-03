package com.fintech.demo.order.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.util.StringUtils
import org.springframework.web.filter.OncePerRequestFilter

/**
 * 【職責】Authorization: Bearer → SecurityContext。
 * 【技巧】配合同套件 [JwtTokenProvider] 使用；override 參數在 Kotlin 已是非空型別（等同 Java 的 `@NonNull`）。
 * 【概念】教學 Demo 以可講清邊界為優先。
 */
@Component
class JwtAuthenticationFilter(
    private val tokenProvider: JwtTokenProvider,
) : OncePerRequestFilter() {

    /**
     * 【職責】將有效 Bearer JWT 轉換為 Spring Security 的 Authentication。
     * 【技巧】只有 Context 尚未有身分時才建立 authority，最後一律繼續 filter chain。
     * 【概念】Filter 是 HTTP token 與框架 SecurityContext 之間的轉接層。
     */
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val token = resolve(request)
        if (token != null && tokenProvider.validateToken(token) &&
            SecurityContextHolder.getContext().authentication == null
        ) {
            val username = tokenProvider.getUsername(token)
            val authorities = tokenProvider.getRoles(token).map { SimpleGrantedAuthority(it) }
            val auth = UsernamePasswordAuthenticationToken(username, null, authorities)
            auth.details = WebAuthenticationDetailsSource().buildDetails(request)
            SecurityContextHolder.getContext().authentication = auth
        }
        filterChain.doFilter(request, response)
    }

    /**
     * 【職責】從 Authorization header 擷取 Bearer token。
     * 【技巧】先檢查 header 有文字且以前綴開頭，再移除固定前綴。
     * 【概念】集中解析可避免各端點各自處理 header 格式而產生差異。
     */
    private fun resolve(request: HttpServletRequest): String? {
        val header = request.getHeader("Authorization")
        return if (StringUtils.hasText(header) && header.startsWith(BEARER)) {
            header.substring(BEARER.length)
        } else {
            null
        }
    }

    companion object {
        private const val BEARER = "Bearer "
    }
}
