package com.fintech.demo.order.infrastructure

import com.fintech.demo.order.domain.Role
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

/**
 * 【職責】使用者帳號（登入／RBAC 基礎表）。
 * 【技巧】一般 class + `var`（**禁止** data class）：`kotlin-jpa` 補無參建構子，`allOpen` 讓 Hibernate 可代理。
 * 【概念】為何不用 data class？JPA Entity 必須可變，且 equals／hashCode 不宜含全部欄位；
 *         JWT 讀 passwordHash／role。登入回應才用 LoginResponse data class。
 */
@Entity
@Table(name = "users")
class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(nullable = false, unique = true, length = 64)
    var username: String? = null

    @Column(name = "password_hash", nullable = false, length = 100)
    var passwordHash: String? = null

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    var role: Role? = null
}
