package com.fintech.demo.order.security

import com.fintech.demo.order.common.NotFoundException
import com.fintech.demo.order.domain.Role
import com.fintech.demo.order.infrastructure.UserEntity
import com.fintech.demo.order.infrastructure.UserRepository
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component

/**
 * 【職責】從 SecurityContext 解析目前登入用戶（含 DB id／角色）。
 * 【技巧】以帳號回查 users，取得可信的資料庫主鍵，而不是相信前端傳來的 userId。
 * 【概念】Service 是 Demo 最常說明的「流程編排」層。
 */
@Component
class CurrentUserService(
    private val userRepository: UserRepository,
) {

    fun requireUser(): UserEntity {
        val auth = SecurityContextHolder.getContext().authentication
        if (auth == null || !auth.isAuthenticated || auth.name == null || "anonymousUser" == auth.name) {
            throw NotFoundException("not authenticated")
        }
        return userRepository.findByUsername(auth.name)
            .orElseThrow { NotFoundException("user not found") }
    }

    /** 【技巧】DB 取回的實體必有主鍵，故此處以 `!!` 收斂為非空 userId 供交易流程使用。 */
    fun requireUserId(): Long = requireUser().id!!

    fun isAdmin(): Boolean = requireUser().role == Role.ADMIN
}
