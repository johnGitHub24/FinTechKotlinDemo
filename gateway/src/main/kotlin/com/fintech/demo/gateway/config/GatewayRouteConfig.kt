package com.fintech.demo.gateway.config

import org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.addRequestHeader
import org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route
import org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http
import org.springframework.cloud.gateway.server.mvc.predicate.GatewayRequestPredicates.path
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.ServerResponse

/**
 * 【職責】依路徑拆到業務微服務（分散式 HTTP 入口）。
 * 【技巧】注入 [ServiceUrlsProperties]，以 Kotlin 屬性語法取值（取代 Java record 的 `orderUrl()`）：
 *         `urls.orderUrl`、`urls.accountUrl`（對應 yml `fintech.services.*-url`）。
 *         較具體的 account 路由先註冊，避免被 `/api` 通配路由吃掉。
 *         （KDoc 內不可直接寫 `/api` 加雙星號：Kotlin 區塊註解可嵌套，會被當成開啟新註解。）
 * 【概念】為何這裡用不可變 Properties？
 *         組態屬「啟動後不可變」；Gateway 路由建立時讀一次即可。
 *         前端只打 Gateway；JWT 仍由各下游驗證。
 *         （Entity 需 Hibernate 可變欄位，不用 `data class`，見 account-service `AccountEntity`。）
 */
@Configuration
class GatewayRouteConfig {

    /**
     * 【職責】帳戶／持倉路徑 → account-service。
     * 【技巧】`http(urls.accountUrl)`：Kotlin 屬性讀取；compose／K8s 可用環境變數覆寫 URL。
     * 【概念】具體路徑優先，避免被通用 `/api` 通配路由攔截。
     */
    @Bean
    fun accountRoutes(urls: ServiceUrlsProperties): RouterFunction<ServerResponse> =
        route("account-api")
            .route(path("/api/accounts/**"), http(urls.accountUrl))
            .route(path("/api/positions/**"), http(urls.accountUrl))
            .route(path("/api/positions"), http(urls.accountUrl))
            .before(addRequestHeader("X-Demo-Via-Gateway", "1"))
            .build()

    /**
     * 【職責】其餘 `/api` 通配路由 → order-service。
     * 【技巧】`http(urls.orderUrl)`：與 [ServiceUrlsProperties.orderUrl] 對應。
     * 【概念】統一前端入口，下游各自驗證 JWT；加 X-Demo-Via-Gateway 供 demoTrace。
     */
    @Bean
    fun orderRoutes(urls: ServiceUrlsProperties): RouterFunction<ServerResponse> =
        route("order-api")
            .route(path("/api/**"), http(urls.orderUrl))
            .before(addRequestHeader("X-Demo-Via-Gateway", "1"))
            .build()
}
