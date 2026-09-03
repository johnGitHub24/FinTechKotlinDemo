package com.fintech.demo.account.infrastructure

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.math.BigDecimal

/**
 * 【職責】用戶現金帳戶持久化（userId 唯一）。
 * 【技巧】一般 `class` + `var`（非 `data class`）：Kotlin 屬性自動產生 getter／setter，取代 Lombok
 *         `@Getter`／`@Setter`；`kotlin-jpa` 外掛補無參建構子，`allOpen` 讓 Entity 非 final 以支援
 *         Hibernate lazy proxy。`uniqueConstraints` 保證一用戶一帳戶。
 * 【概念】為何不用 `data class`？Entity 是帳本真相來源且可變，`equals`／`hashCode` 不應由全欄位推導
 *         （JPA 身分應以 `id` 為準）；對外契約用不可變 `AccountDto`。
 */
@Entity
@Table(name = "accounts", uniqueConstraints = [UniqueConstraint(columnNames = ["user_id"])])
class AccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(name = "user_id", nullable = false)
    var userId: Long = 0

    @Column(name = "cash_balance", nullable = false, precision = 18, scale = 2)
    var cashBalance: BigDecimal = BigDecimal.ZERO

    @Column(nullable = false, length = 8)
    var currency: String = "TWD"
}
