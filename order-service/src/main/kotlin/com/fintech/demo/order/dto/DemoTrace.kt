package com.fintech.demo.order.dto

import java.time.Instant

/**
 * 【職責】附加於 [OrderResponse] 的 Demo 過程追蹤。
 * 【技巧】data class；hops 於工廠用不可變複本組裝。
 * 【概念】舊客戶端可忽略此欄位；前端用來渲染 PROCESS FLOW。
 */
data class DemoTrace(
    val requestId: String,
    val action: String,
    val viaGateway: Boolean,
    val inferredStage: String?,
    val orderId: Long?,
    val orderStatus: String?,
    val hops: List<DemoHop>,
    val at: Instant,
)
