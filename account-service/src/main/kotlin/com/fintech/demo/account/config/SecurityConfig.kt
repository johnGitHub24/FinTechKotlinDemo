package com.fintech.demo.account.config

import com.fintech.demo.account.security.JwtAuthenticationFilter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.HttpStatusEntryPoint
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter

/**
 * 【職責】無狀態 JWT FilterChain；actuator／internal 放行。
 * 【技巧】internal 以自訂 header token 驗證，不走 JWT，方便 Feign／Job 呼叫；
 *         `requestMatchers(*PUBLIC)` 用 spread 運算子展開 vararg。
 * 【概念】業務 API 要登入；內部同步路徑用共享 secret，Demo 等級即可。
 */
@Configuration
class SecurityConfig(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
) {

    @Bean
    fun filterChain(http: HttpSecurity): SecurityFilterChain {
        http.csrf { it.disable() }
            .headers { headers -> headers.frameOptions { it.disable() } }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                auth.requestMatchers(*PUBLIC).permitAll()
                    .anyRequest().authenticated()
            }
            .exceptionHandling { ex ->
                ex.authenticationEntryPoint(HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                    .accessDeniedHandler { _, res, _ -> res.sendError(HttpStatus.FORBIDDEN.value()) }
            }
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter::class.java)
        return http.build()
    }

    private companion object {

        private val PUBLIC = arrayOf(
            "/actuator/**",
            "/api/internal/**",
            "/h2-console/**",
        )
    }
}
