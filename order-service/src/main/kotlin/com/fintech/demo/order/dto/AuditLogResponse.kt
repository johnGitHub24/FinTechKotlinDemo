package com.fintech.demo.order.dto

import java.time.Instant

/**
 * 【職責】審計紀錄查詢回應 DTO。
 * 【技巧】一般 class + `var`：Service 逐欄從 Entity 映射。
 * 【概念】審計是證據鏈；映射階段可變。純快照契約亦可改 data class（見 [AccountResponse]）。
 */
class AuditLogResponse {

    var id: Long? = null

    var action: String? = null

    var resource: String? = null

    var detail: String? = null

    var username: String? = null

    var createdAt: Instant? = null
}
