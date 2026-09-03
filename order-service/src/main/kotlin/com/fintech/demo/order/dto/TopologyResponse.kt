package com.fintech.demo.order.dto

import java.time.Instant

/**
 * 【職責】Demo 拓撲探測回應（服務燈＋推斷 S 階）。
 * 【技巧】巢狀 data class；前端同 origin 呼叫，避開跨埠 CORS。
 * 【概念】環境事實層，與單筆 demoTrace 互補。
 */
data class TopologyResponse(
    val services: List<ServiceHealth>,
    val inferredStage: String,
    val at: Instant,
) {

    /** 【職責】單一服務的健康燈號（id／顯示名／埠／base URL／是否 UP）。 */
    data class ServiceHealth(
        val id: String,
        val label: String,
        val port: Int,
        val url: String?,
        val up: Boolean,
    )
}
