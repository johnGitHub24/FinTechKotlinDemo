package com.fintech.demo.order.infrastructure

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import java.time.Instant

/**
 * 【職責】審計軌跡（後台 B4）；種子資料對應具體訂單動作。
 * 【技巧】一般 class + `var`（**禁止** data class）；`@PrePersist` 補 createdAt。
 * 【概念】為何不用 data class？JPA Entity 必須可變。規則：事件／回應 → data class；Entity → 一般 class。
 */
@Entity
@Table(name = "audit_log")
class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(nullable = false, length = 64)
    var action: String? = null

    @Column(nullable = false, length = 64)
    var resource: String? = null

    @Column(length = 512)
    var detail: String? = null

    @Column(nullable = false, length = 64)
    var username: String? = null

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant? = null

    @PrePersist
    fun onCreate() {
        createdAt = Instant.now()
    }
}
