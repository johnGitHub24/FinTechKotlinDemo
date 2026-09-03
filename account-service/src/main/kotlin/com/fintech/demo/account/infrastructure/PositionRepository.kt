package com.fintech.demo.account.infrastructure

import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional

/**
 * 【職責】持倉 Repository。
 * 【技巧】Spring Data 方法名／JPQL 產生查詢。
 * 【概念】資料存取與領域規則分離，避免 Repository 膨脹。
 */
interface PositionRepository : JpaRepository<PositionEntity, Long> {

    fun findByUserId(userId: Long): List<PositionEntity>

    fun findByUserIdAndSymbol(userId: Long, symbol: String): Optional<PositionEntity>
}
