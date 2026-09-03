package com.fintech.demo.order.client

import com.fintech.demo.common.dto.AccountDto
import com.fintech.demo.common.dto.ApplyTradeRequest
import com.fintech.demo.common.event.TradeExecutedEvent
import com.fintech.demo.order.common.BusinessException
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

/**
 * 【職責】同步通知 account-service 入帳（Kafka 關閉時的分散式路徑）。
 * 【技巧】預設 feign-sync=true；失敗拋 BusinessException，讓 execute 交易回滾，避免 ACCEPTED 與 Portal 帳本脫節。
 * 【概念】Kafka on → 走 trade-events（略過 Feign）；Kafka off + feign-sync → Feign 強一致寫 account。
 */
@Service
class AccountSyncService(
    private val accountClient: AccountClient,
    @Value("\${fintech.account.feign-sync:true}") private val feignSync: Boolean,
    @Value("\${fintech.kafka.enabled:false}") private val kafkaEnabled: Boolean,
    @Value("\${fintech.job.token:demo-job-token}") private val internalToken: String,
) {

    /**
     * 【職責】在 Feign 同步模式讀取 account-service 的現金餘額。
     * 【技巧】Kafka 已啟用或同步開關關閉時直接略過；遠端失敗記錄 warn 並降級為 null。
     * 【概念】此讀取為可選跨服務整合，讓單體本機 Demo 不依賴 account-service。
     */
    fun fetchCash(userId: Long): AccountDto? {
        if (!feignSync || kafkaEnabled) {
            return null
        }
        return try {
            accountClient.getAccount(userId, internalToken)
        } catch (ex: Exception) {
            log.warn("account-service getAccount failed userId={}: {}", userId, ex.message)
            null
        }
    }

    /**
     * 【職責】把成交事件同步轉為 account-service 的入帳請求。
     * 【技巧】只在非 Kafka 的 Feign 模式組裝 ApplyTradeRequest；失敗必須上拋，與 order 本機帳本同進退。
     * 【概念】Kafka 與同步 HTTP 是兩條互斥的服務整合路徑，避免同筆成交重複入帳。
     */
    fun syncTrade(event: TradeExecutedEvent) {
        if (!feignSync || kafkaEnabled) {
            return
        }
        try {
            // 【技巧】事件欄位以 `!!` 收斂為非空：成交事件必帶完整帳務欄位（等同 Java 版拆箱前提）
            val req = ApplyTradeRequest()
            req.orderId = event.orderId!!
            req.userId = event.userId!!
            req.symbol = event.symbol!!
            req.side = event.side!!
            req.quantity = event.quantity
            req.price = event.price!!
            req.notional = event.notional!!
            accountClient.applyTrade(event.userId!!, req, internalToken)
        } catch (ex: Exception) {
            log.error("account-service applyTrade failed orderId={}: {}", event.orderId, ex.message)
            throw BusinessException(
                "account sync failed (orderId=" + event.orderId + "): " + ex.message,
            )
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(AccountSyncService::class.java)
    }
}
