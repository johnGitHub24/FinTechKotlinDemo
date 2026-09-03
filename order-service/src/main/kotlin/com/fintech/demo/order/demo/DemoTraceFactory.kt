package com.fintech.demo.order.demo

import com.fintech.demo.order.dto.DemoHop
import com.fintech.demo.order.dto.DemoTrace
import java.time.Instant
import java.util.UUID

/**
 * 【職責】組裝 create／execute／cancel 的 demoTrace。
 * 【技巧】Kotlin `object`（等同 Java 的 final class + private ctor + static 方法）；
 *         viaGateway 時在 hops 前端插入 gateway；risk 成敗都寫 hop。
 * 【概念】輕量展演契約，讓前端 PROCESS FLOW 有事實依據。
 */
object DemoTraceFactory {

    fun forCreate(viaGateway: Boolean, orderId: Long?, status: String?): DemoTrace {
        val hops = mutableListOf<DemoHop>()
        if (viaGateway) {
            hops.add(DemoHop.of("gateway", 8080, true, "route /api/** → order"))
        }
        hops.add(DemoHop.of("order-service", 8081, true, "persist PENDING order"))
        return build("CREATE_ORDER", viaGateway, orderId, status, hops)
    }

    fun forExecute(
        viaGateway: Boolean,
        orderId: Long?,
        status: String?,
        riskOk: Boolean,
        riskDetail: String?,
    ): DemoTrace {
        val hops = mutableListOf<DemoHop>()
        if (viaGateway) {
            hops.add(DemoHop.of("gateway", 8080, true, "route /api/** → order"))
        }
        hops.add(DemoHop.of("order-service", 8081, true, "execute flow"))
        hops.add(DemoHop.of("risk-service", 8082, riskOk, riskDetail))
        return build("EXECUTE", viaGateway, orderId, status, hops)
    }

    fun forCancel(viaGateway: Boolean, orderId: Long?, status: String?): DemoTrace {
        val hops = mutableListOf<DemoHop>()
        if (viaGateway) {
            hops.add(DemoHop.of("gateway", 8080, true, "route /api/** → order"))
        }
        hops.add(DemoHop.of("order-service", 8081, true, "cancel PENDING → CANCELLED"))
        return build("CANCEL", viaGateway, orderId, status, hops)
    }

    private fun build(
        action: String,
        viaGateway: Boolean,
        orderId: Long?,
        status: String?,
        hops: List<DemoHop>,
    ): DemoTrace = DemoTrace(
        requestId = UUID.randomUUID().toString(),
        action = action,
        viaGateway = viaGateway,
        inferredStage = null,
        orderId = orderId,
        orderStatus = status,
        hops = hops.toList(),
        at = Instant.now(),
    )
}
