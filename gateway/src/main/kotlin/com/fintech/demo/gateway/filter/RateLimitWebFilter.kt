package com.fintech.demo.gateway.filter

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max

/**
 * 【職責】Gateway 入口輕量限流：依客戶端鍵做每秒固定視窗計數，超限回 429。
 * 【技巧】Gateway MVC（Servlet）用 [OncePerRequestFilter]；Demo 用進程內
 *         [ConcurrentHashMap] 計數（免強制 Redis）。類名對齊 APIGatewayMQ 的
 *         `RateLimitWebFilter`，方便口述「入口有限流」。
 * 【概念】限流放在 Filter 而非 Controller：所有進入 Gateway 的請求在轉發下游前先被保護。
 *         正式多副本應改 Redis INCR（見 APIGatewayMQ）；本 Demo 證明機制存在即可。
 * 【邊界】不做認證、不解析 body；閾值來自 `fintech.gateway.rate-limit.per-second`。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
@ConditionalOnProperty(
    name = ["fintech.gateway.rate-limit.enabled"],
    havingValue = "true",
    matchIfMissing = true,
)
class RateLimitWebFilter(
    @Value("\${fintech.gateway.rate-limit.per-second:80}") limitPerSecond: Int,
) : OncePerRequestFilter() {

    private val limitPerSecond: Int = max(1, limitPerSecond)

    /** key = clientKey + ":" + epochSecond → count */
    private val windows: MutableMap<String, AtomicInteger> = ConcurrentHashMap()

    /**
     * 【職責】對非 actuator／OPTIONS 請求做 1 秒視窗計數；超限寫 429 JSON。
     * 【技巧】window key 含 epoch 秒，自然過期；順便清掉非當秒的舊 key 避免 map 膨脹。
     * 【概念】固定視窗實作簡單，適合 Demo；邊界秒可能短暫突衝，與令牌桶不同。
     */
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val path: String? = request.requestURI
        if (path != null && (path.startsWith("/actuator") || "OPTIONS".equals(request.method, ignoreCase = true))) {
            filterChain.doFilter(request, response)
            return
        }

        val clientKey = resolveClientKey(request)
        val epochSec = System.currentTimeMillis() / 1000L
        val windowKey = "$clientKey:$epochSec"
        windows.keys.removeIf { !it.endsWith(":$epochSec") }

        val count = windows.computeIfAbsent(windowKey) { AtomicInteger(0) }.incrementAndGet()
        if (count > limitPerSecond) {
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.setHeader("Retry-After", "1")
            response.contentType = MediaType.APPLICATION_JSON_VALUE
            val body = """{"errorCode":"RATE_LIMIT_EXCEEDED","message":"Too many requests, retry later"}"""
                .toByteArray(StandardCharsets.UTF_8)
            response.outputStream.write(body)
            return
        }
        filterChain.doFilter(request, response)
    }

    /** 優先 X-Forwarded-For 第一個 IP，否則 remoteAddr。 */
    private fun resolveClientKey(request: HttpServletRequest): String {
        val forwarded = request.getHeader("X-Forwarded-For")
        if (!forwarded.isNullOrBlank()) {
            return forwarded.split(",")[0].trim()
        }
        val remote: String? = request.remoteAddr
        return if (remote.isNullOrBlank()) "unknown" else remote
    }
}
