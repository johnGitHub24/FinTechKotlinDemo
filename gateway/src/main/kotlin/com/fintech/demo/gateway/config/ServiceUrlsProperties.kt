package com.fintech.demo.gateway.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.bind.DefaultValue

/**
 * 【職責】綁定下游服務基底 URL（order／risk／account），供 [GatewayRouteConfig] 路由轉發。
 * 【技巧】Kotlin `data class` + `@ConfigurationProperties`（Spring Boot 3 constructor binding）：
 *         主建構子的 `val` 直接產生不可變屬性、`getOrderUrl()`／`getRiskUrl()`／`getAccountUrl()`、
 *         equals／hashCode／toString，免手寫 getter／setter；缺省值用 [DefaultValue]。
 * 【概念】為何用 `data class`？
 *         （1）不可變組態／契約：啟動後不應被執行期改寫 URL，避免路由中途被誤改。
 *         （2）Properties、API 回應、Kafka 事件同屬「組裝後唯讀」——優先 `data class`。
 *         （3）對照：JPA Entity 需 Hibernate 代理與可變欄位，仍用一般 `class` + `var`。
 *         呼叫端見 [GatewayRouteConfig]：注入本 data class 後用 `urls.orderUrl`／`urls.accountUrl`
 *         （Kotlin 屬性語法，取代 Java record 的 `orderUrl()`）。
 */
@ConfigurationProperties(prefix = "fintech.services")
data class ServiceUrlsProperties(
    @param:DefaultValue("http://localhost:8081") val orderUrl: String,
    @param:DefaultValue("http://localhost:8082") val riskUrl: String,
    @param:DefaultValue("http://localhost:8084") val accountUrl: String,
)
