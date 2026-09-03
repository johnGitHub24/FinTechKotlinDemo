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
 * 【職責】持倉列（userId + symbol 唯一）。
 * 【技巧】一般 `class` + `var`（非 `data class`）：Kotlin 屬性即 getter／setter；unique 複合鍵支援 upsert。
 * 【概念】為何不用 `data class`？JPA Entity 必須可變，且身分應以 `id` 判定而非全欄位。
 *         對外快照用不可變 `PositionDto`。
 */
@Entity
@Table(name = "positions", uniqueConstraints = [UniqueConstraint(columnNames = ["user_id", "symbol"])])
class PositionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(name = "user_id", nullable = false)
    var userId: Long = 0

    @Column(nullable = false, length = 20)
    var symbol: String = ""

    @Column(nullable = false)
    var quantity: Int = 0

    @Column(name = "avg_price", nullable = false, precision = 18, scale = 4)
    var avgPrice: BigDecimal = BigDecimal.ZERO
}
