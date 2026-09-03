package com.fintech.demo.account.security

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
 * 【職責】`Authorization: Bearer` → SecurityContext（無狀態）。
 * 【技巧】principal 放 username、credentials 放原始 token；userId 由 Controller 再調
 *         [JwtTokenProvider.getUserId]。Kotlin override 的參數宣告為非空，取代 Java 的 `@NonNull`。
 * 【概念】Filter 只負責「是誰」與角色，帳本查詢用 uid claim。
 */
@Component
class JwtAuthenticationFilter(
    private val tokenProvider: JwtTokenProvider,
) : OncePerRequestFilter() {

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
            val auth = UsernamePasswordAuthenticationToken(username, token, authorities)
            auth.details = WebAuthenticationDetailsSource().buildDetails(request)
            SecurityContextHolder.getContext().authentication = auth
        }
        filterChain.doFilter(request, response)
    }

    private fun resolve(request: HttpServletRequest): String? {
        val header = request.getHeader("Authorization") ?: return null
        return if (StringUtils.hasText(header) && header.startsWith(BEARER)) {
            header.substring(BEARER.length)
        } else {
            null
        }
    }

    private companion object {
        private const val BEARER = "Bearer "
    }
}
