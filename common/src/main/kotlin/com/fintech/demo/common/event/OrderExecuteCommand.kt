package com.fintech.demo.common.event

/**
 * 【職責】Kafka order-events：建立後非同步執行。
 * 【技巧】`data class`：自動 getter／equals／hashCode；Jackson／Kafka 以 property 名序列化，
 *         欄位名與原 Java `record` 一致。
 * 【概念】為何不可變？Kafka 事件是「已發生之事」——發出後不應被消費端改寫 payload。
 *         對照：JPA Entity、需逐步 setter 的 Request → 一般 class + `var`。
 */
data class OrderExecuteCommand(
    val orderId: Long?,
    val userId: Long?
)
