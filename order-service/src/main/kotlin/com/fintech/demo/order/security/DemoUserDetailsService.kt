package com.fintech.demo.order.security

import com.fintech.demo.order.infrastructure.UserRepository
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service

/**
 * 【職責】自 users 表載入帳密與 ROLE_。
 * 【技巧】角色以 `ROLE_` 前綴組裝成 authority，對齊 SecurityConfig 的 `hasRole("ADMIN")`。
 * 【概念】Service 是 Demo 最常說明的「流程編排」層。
 */
@Service
class DemoUserDetailsService(
    private val userRepository: UserRepository,
) : UserDetailsService {

    override fun loadUserByUsername(username: String): UserDetails {
        val entity = userRepository.findByUsername(username)
            .orElseThrow { UsernameNotFoundException(username) }
        val roleName = "ROLE_" + entity.role!!.name
        return User.withUsername(entity.username)
            .password(entity.passwordHash)
            .authorities(listOf(SimpleGrantedAuthority(roleName)))
            .build()
    }
}
