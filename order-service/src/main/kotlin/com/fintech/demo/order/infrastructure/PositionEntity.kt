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
 * 【職責】持倉（後台 B2）；與 ACCEPTED 買單串連。
 * 【技巧】一般 class + `var`（**禁止** data class）：JPA 需無參建構與可變欄位。
 * 【概念】為何不用 data class？Entity 有生命週期／dirty checking。API 持倉快照見 PositionResponse。
 *         規則：Properties／回應／Kafka 事件 → data class；JPA Entity／需可寫屬性的 Request → 一般 class。
 */
@Entity
@Table(name = "positions", uniqueConstraints = [UniqueConstraint(columnNames = ["user_id", "symbol"])])
class PositionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(name = "user_id", nullable = false)
    var userId: Long? = null

    @Column(nullable = false, length = 20)
    var symbol: String? = null

    @Column(nullable = false)
    var quantity: Int? = null

    @Column(name = "avg_price", nullable = false, precision = 18, scale = 4)
    var avgPrice: BigDecimal? = null
}
