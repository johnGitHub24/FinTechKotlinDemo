package com.fintech.demo.order.demo

import com.fintech.demo.order.dto.TopologyResponse.ServiceHealth
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * 【職責】驗證拓撲階段推斷規則 S1／S2／S3。
 * 【技巧】`inferStage` 位於 TopologyService 的 companion object，測試以類別名直接呼叫。
 */
class TopologyServiceInferStageTest {

    @Test
    fun inferStage_orderOnly_isS1() {
        assertThat(
            TopologyService.inferStage(
                listOf(
                    sh("order", true),
                    sh("risk", false),
                    sh("gateway", false),
                    sh("account", false),
                ),
            ),
        ).isEqualTo("S1")
    }

    @Test
    fun inferStage_orderAndRisk_isS2() {
        assertThat(
            TopologyService.inferStage(
                listOf(
                    sh("order", true),
                    sh("risk", true),
                    sh("gateway", false),
                    sh("account", false),
                ),
            ),
        ).isEqualTo("S2")
    }

    @Test
    fun inferStage_withGateway_isS3() {
        assertThat(
            TopologyService.inferStage(
                listOf(
                    sh("order", true),
                    sh("risk", true),
                    sh("gateway", true),
                    sh("account", false),
                ),
            ),
        ).isEqualTo("S3")
    }

    private fun sh(id: String, up: Boolean): ServiceHealth = ServiceHealth(id, id, 0, "http://x", up)
}
