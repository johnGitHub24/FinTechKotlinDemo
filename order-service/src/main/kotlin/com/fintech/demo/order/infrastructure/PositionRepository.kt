package com.fintech.demo.order.infrastructure

import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional

/**
 * 【職責】持倉持久化存取。
 * 【技巧】`findByUserIdAndSymbol` 對齊「一人一標的一列」模型。
 * 【概念】成交後 upsert 持倉；賣出前必須先有足夠數量。
 */
interface PositionRepository : JpaRepository<PositionEntity, Long> {

    fun findByUserId(userId: Long): List<PositionEntity>

    fun findByUserIdAndSymbol(userId: Long, symbol: String): Optional<PositionEntity>
}
