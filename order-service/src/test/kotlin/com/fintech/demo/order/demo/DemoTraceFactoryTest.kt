package com.fintech.demo.order.demo

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * 【職責】驗證 DemoTraceFactory 組裝 hops／viaGateway。
 * 【技巧】以 `map { it.service }` 取代 Java 的 AssertJ `extracting(DemoHop::service)`，避免多載歧義。
 */
class DemoTraceFactoryTest {

    @Test
    fun executeTrace_whenRiskOk_shouldIncludeOrderAndRiskHops() {
        val t = DemoTraceFactory.forExecute(false, 5L, "ACCEPTED", true, "notional within limit")
        assertThat(t.action).isEqualTo("EXECUTE")
        assertThat(t.hops.map { it.service })
            .containsExactly("order-service", "risk-service")
        assertThat(t.hops[1].ok).isTrue()
    }

    @Test
    fun executeTrace_whenViaGateway_shouldPrefixGatewayHop() {
        val t = DemoTraceFactory.forExecute(true, 5L, "ACCEPTED", true, "ok")
        assertThat(t.viaGateway).isTrue()
        assertThat(t.hops[0].service).isEqualTo("gateway")
    }

    @Test
    fun executeTrace_whenRiskFails_shouldMarkRiskHopDown() {
        val t = DemoTraceFactory.forExecute(false, 5L, "REJECTED", false, "over limit")
        assertThat(t.hops[1].ok).isFalse()
        assertThat(t.hops[1].detail).contains("over limit")
    }
}
