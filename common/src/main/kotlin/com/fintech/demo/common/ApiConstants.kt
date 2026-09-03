package com.fintech.demo.common

/**
 * 【職責】跨服務共用常數（API 前綴、Kafka topic 名等）。
 * 【技巧】Kotlin `object` + `const val`：編譯後仍是 static final 欄位，Java 端維持
 *         `ApiConstants.TOPIC_ORDER_EVENTS` 寫法；語言層即禁止實例化，免寫 private 建構子。
 * 【概念】Topic 名集中宣告，Producer／Consumer 避免字串漂移。
 *         order-events＝下單執行；trade-events＝成交入帳（account-service）。
 */
object ApiConstants {

    const val API_PREFIX: String = "/api"

    const val TOPIC_ORDER_EVENTS: String = "order-events"

    /** order 成交後發布；account-service 消費入帳。 */
    const val TOPIC_TRADE_EVENTS: String = "trade-events"
}
