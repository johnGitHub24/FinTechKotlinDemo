package com.fintech.demo.account.application

import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import com.fintech.demo.common.dto.AccountDto
import com.fintech.demo.common.dto.PositionDto
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import java.time.Duration

/**
 * 【職責】讀側查詢＋可選 Redis 快取；入帳後淘汰 cache key。
 * 【技巧】`ObjectProvider<StringRedisTemplate>`：redis 關閉時無 bean 也不炸；TTL 見 `fintech.redis.ttl-seconds`。
 *         `getIfAvailable()` 回傳平台型別，Kotlin 端以 `?: return` 提早退出。
 * 【概念】Cache-aside：miss 打 DB 再寫入；寫路徑（applyTrade）必須 delete，避免髒讀。
 */
@Service
class AccountQueryService(
    private val ledgerService: AccountLedgerService,
    private val redisTemplateProvider: ObjectProvider<StringRedisTemplate>,
    private val objectMapper: ObjectMapper,
    @Value("\${fintech.redis.enabled:true}") private val redisEnabled: Boolean,
    @Value("\${fintech.redis.ttl-seconds:600}") ttlSeconds: Long,
) {

    private val ttl: Duration = Duration.ofSeconds(ttlSeconds)

    /**
     * 【職責】以 cache-aside 模式讀取帳戶資料。
     * 【技巧】Redis 命中時反序列化回 DTO；miss 或失敗時查帳本並回填快取。
     * 【概念】讀側快取降低資料庫壓力，但帳本仍是唯一真實來源。
     */
    fun getAccount(userId: Long): AccountDto {
        val key = accountKey(userId)
        if (redisEnabled) {
            getCache(key)?.let { cached ->
                try {
                    return objectMapper.readValue(cached, AccountDto::class.java)
                } catch (e: JsonProcessingException) {
                    log.warn("account cache decode failed userId={}", userId)
                }
            }
        }
        val dto = ledgerService.getAccount(userId)
        putCache(key, dto)
        return dto
    }

    /**
     * 【職責】以 cache-aside 模式讀取使用者持倉。
     * 【技巧】使用獨立 positions key 與 [TypeReference] 還原泛型清單（Kotlin 用匿名物件表達式）。
     * 【概念】帳戶與持倉分 key 可在資料更新後精確失效。
     */
    fun listPositions(userId: Long): List<PositionDto> {
        val key = positionsKey(userId)
        if (redisEnabled) {
            getCache(key)?.let { cached ->
                try {
                    return objectMapper.readValue(cached, object : TypeReference<List<PositionDto>>() {})
                } catch (e: JsonProcessingException) {
                    log.warn("positions cache decode failed userId={}", userId)
                }
            }
        }
        val list = ledgerService.listPositions(userId)
        putCache(key, list)
        return list
    }

    /** 入帳後清除 account／positions 快取。 */
    fun evict(userId: Long?) {
        if (!redisEnabled || userId == null) {
            return
        }
        val redis = redisTemplateProvider.getIfAvailable() ?: return
        redis.delete(accountKey(userId))
        redis.delete(positionsKey(userId))
        log.debug("evicted cache userId={}", userId)
    }

    /**
     * 【職責】安全讀取 Redis 字串快取值。
     * 【技巧】Redis bean 不存在或連線失敗時記錄 warn 並回傳 null 讓呼叫端查 DB。
     * 【概念】快取是最佳化而非可用性單點，失敗不可阻斷帳戶查詢。
     */
    private fun getCache(key: String): String? {
        val redis = redisTemplateProvider.getIfAvailable() ?: return null
        return try {
            redis.opsForValue().get(key)
        } catch (ex: Exception) {
            log.warn("redis get failed key={}: {}", key, ex.message)
            null
        }
    }

    /**
     * 【職責】將讀模型序列化後寫入具有 TTL 的 Redis 快取。
     * 【技巧】僅在啟用與 bean 可用時寫入，序列化或連線失敗只記錄 warn。
     * 【概念】短 TTL 與顯式失效共同控制快取資料的陳舊程度。
     */
    private fun putCache(key: String, value: Any) {
        if (!redisEnabled) {
            return
        }
        val redis = redisTemplateProvider.getIfAvailable() ?: return
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl)
        } catch (ex: Exception) {
            log.warn("redis put failed key={}: {}", key, ex.message)
        }
    }

    internal companion object {

        private val log = LoggerFactory.getLogger(AccountQueryService::class.java)

        internal fun accountKey(userId: Long) = "account:$userId"

        internal fun positionsKey(userId: Long) = "positions:$userId"
    }
}
