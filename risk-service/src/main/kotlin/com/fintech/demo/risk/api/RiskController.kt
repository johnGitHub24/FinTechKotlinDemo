package com.fintech.demo.risk.api

import com.fintech.demo.common.dto.RiskCheckRequest
import com.fintech.demo.common.dto.RiskCheckResponse
import com.fintech.demo.risk.application.RiskService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * 【職責】風控 HTTP API，供 order-service Feign 呼叫。
 * 【技巧】只做參數／驗證／HTTP 狀態；商業規則在 Service。
 *         建構子注入直接寫在主建構子；kotlin-spring plugin 會自動 open 這個 `@RestController`。
 * 【概念】薄 Controller 利於測試與替換傳輸層。
 */
@RestController
@RequestMapping("/api/risk")
class RiskController(private val riskService: RiskService) {

    @PostMapping("/check")
    fun check(@Valid @RequestBody request: RiskCheckRequest): RiskCheckResponse = riskService.check(request)
}
