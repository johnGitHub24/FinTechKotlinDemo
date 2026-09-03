package com.fintech.demo.order.infrastructure

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.math.BigDecimal

/**
 * 【職責】用戶現金帳戶（後台餘額 B1）；JPA 實體對應 `accounts`。
 * 【技巧】一般 class + `var`（**禁止** data class）；與 `users` 一對一。
 * 【概念】為何不用 data class？Entity 可變；對外餘額契約見 AccountDto／AccountResponse data class。
 */
@Entity
@Table(name = "accounts", uniqueConstraints = [UniqueConstraint(columnNames = ["user_id"])])
class AccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(name = "user_id", nullable = false)
    var userId: Long? = null

    @Column(name = "cash_balance", nullable = false, precision = 18, scale = 2)
    var cashBalance: BigDecimal? = null

    @Column(nullable = false, length = 8)
    var currency: String = "TWD"
}
