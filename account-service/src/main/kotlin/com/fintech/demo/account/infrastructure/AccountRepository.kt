package com.fintech.demo.account.infrastructure

import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional

/**
 * 【職責】帳戶 Repository。
 * 【技巧】Spring Data 方法名／JPQL 產生查詢；Kotlin `interface` 直接繼承 [JpaRepository]。
 * 【概念】資料存取與領域規則分離，避免 Repository 膨脹。
 */
interface AccountRepository : JpaRepository<AccountEntity, Long> {

    fun findByUserId(userId: Long): Optional<AccountEntity>
}
