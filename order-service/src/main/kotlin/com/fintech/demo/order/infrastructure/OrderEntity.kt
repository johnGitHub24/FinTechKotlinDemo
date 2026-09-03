package com.fintech.demo.order.infrastructure

import com.fintech.demo.order.domain.OrderSide
import com.fintech.demo.order.domain.OrderStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant

/**
 * 【職責】委託／成交歷史（前台 blotter + 後台歷史 B3）。
 * 【技巧】一般 class + `var`（**禁止** data class）：JPA 需要無參建構與可變欄位，
 *         data class 的 equals／hashCode 含全部欄位會干擾 dirty checking／集合語意。
 * 【概念】為何不用 data class？Entity 有生命週期／dirty checking，必須可變。
 *         規則：Properties／API 回應／Kafka 事件 → data class；JPA Entity／需可寫屬性的 Request → 一般 class。
 */
@Entity
@Table(name = "orders")
class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(name = "user_id", nullable = false)
    var userId: Long? = null

    @Column(name = "client_order_id", nullable = false, unique = true, length = 64)
    var clientOrderId: String? = null

    @Column(nullable = false, length = 20)
    var symbol: String? = null

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    var side: OrderSide? = null

    @Column(nullable = false)
    var quantity: Int? = null

    @Column(nullable = false, precision = 18, scale = 4)
    var price: BigDecimal? = null

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    var status: OrderStatus? = null

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant? = null

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant? = null

    /** 【技巧】新增時補時間戳；呼叫端（如逾時測試）已指定則保留。 */
    @PrePersist
    fun onCreate() {
        val now = Instant.now()
        if (createdAt == null) {
            createdAt = now
        }
        if (updatedAt == null) {
            updatedAt = now
        }
    }

    @PreUpdate
    fun onUpdate() {
        updatedAt = Instant.now()
    }
}
