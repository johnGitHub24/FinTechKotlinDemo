package com.fintech.demo.order.dto

/**
 * 【職責】demoTrace 單一 hop（過程步驟）。
 * 【技巧】data class 不可變；ok=false 時 detail 寫失敗摘要。
 * 【概念】展演用輕量 trace，非 OpenTelemetry span。
 */
data class DemoHop(
    val service: String,
    val port: Int?,
    val ok: Boolean,
    val detail: String?,
) {

    companion object {
        /** 【技巧】保留 Java 版的靜態工廠寫法，呼叫端維持 `DemoHop.of(...)`。 */
        fun of(service: String, port: Int?, ok: Boolean, detail: String?): DemoHop =
            DemoHop(service, port, ok, detail)
    }
}
