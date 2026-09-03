package com.fintech.demo.order.application

import com.fintech.demo.order.dto.LoginRequest
import com.fintech.demo.order.dto.LoginResponse
import com.fintech.demo.order.infrastructure.UserRepository
import com.fintech.demo.order.security.JwtTokenProvider
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.stereotype.Service

/**
 * 【職責】登入：驗證後簽 JWT（含 uid，供 account-service 跨服務辨識）。
 * 【技巧】帳密驗證委派 AuthenticationManager，uid 由 users 表回查取得穩定主鍵。
 * 【概念】Service 是 Demo 最常說明的「流程編排」層。
 */
@Service
class AuthService(
    private val authenticationManager: AuthenticationManager,
    private val tokenProvider: JwtTokenProvider,
    private val userRepository: UserRepository,
) {

    /**
     * 【職責】驗證使用者帳密並回傳含角色與 uid 的登入結果。
     * 【技巧】交由 AuthenticationManager 驗證，成功後從資料庫取得穩定 userId 再簽 JWT。
     * 【概念】登入流程把身分驗證與權杖簽發集中在 Service，Controller 無需知道安全細節。
     */
    fun login(request: LoginRequest): LoginResponse {
        val authentication = authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken(request.username, request.password),
        )
        val roles = authentication.authorities.map { it.authority }
        val user = userRepository.findByUsername(authentication.name).orElseThrow()
        val token = tokenProvider.generateToken(authentication.name, user.id, roles)
        return LoginResponse(token, authentication.name, roles)
    }
}
