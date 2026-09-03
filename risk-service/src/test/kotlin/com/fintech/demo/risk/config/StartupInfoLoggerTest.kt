package com.fintech.demo.risk.config

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.junit.jupiter.MockitoSettings
import org.mockito.kotlin.whenever
import org.mockito.quality.Strictness
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.core.env.ConfigurableEnvironment
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.charset.StandardCharsets

/**
 * 【職責】驗證啟動橫幅：關閉不印；開啟時印 health／框線；probe=false 不打網路。
 * 【技巧】Mockito Environment；stdout 以 UTF-8 捕捉。
 *         Kotlin 用 mockito-kotlin 的 `whenever` 取代 `Mockito.when`（`when` 是關鍵字）。
 * 【概念】Loop：bootRun 應見「後端已啟動」與本服務 [UP]；單元測不依賴已啟動的埠。
 */
@ExtendWith(MockitoExtension::class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("StartupInfoLogger 單元測試")
class StartupInfoLoggerTest {

    @Mock
    private lateinit var event: ApplicationReadyEvent

    @Mock
    private lateinit var applicationContext: ConfigurableApplicationContext

    @Mock
    private lateinit var env: ConfigurableEnvironment

    private val logger = StartupInfoLogger()

    @Test
    @DisplayName("enabled=false → 不印")
    fun disabled_printsNothing() {
        whenever(event.applicationContext).thenReturn(applicationContext)
        whenever(applicationContext.environment).thenReturn(env)
        whenever(env.getProperty("startup.info.enabled", Boolean::class.javaObjectType, true)).thenReturn(false)

        val out = captureStdout { logger.onApplicationEvent(event) }

        assertThat(out).doesNotContain("後端已啟動")
    }

    @Test
    @DisplayName("enabled + probe=false → 印 health／框線，無 UP/DOWN")
    fun enabled_printsBannerWithoutProbe() {
        whenever(event.applicationContext).thenReturn(applicationContext)
        whenever(applicationContext.environment).thenReturn(env)
        whenever(env.getProperty("startup.info.enabled", Boolean::class.javaObjectType, true)).thenReturn(true)
        whenever(env.getProperty("startup.info.project-name", "FinTechKotlinDemo Risk"))
            .thenReturn("FinTechKotlinDemo Risk")
        whenever(env.getProperty("server.port", "8082")).thenReturn("8082")
        whenever(env.getProperty("startup.info.frontend", "none")).thenReturn("none")
        whenever(env.getProperty("startup.info.auth", Boolean::class.javaObjectType, false)).thenReturn(false)
        whenever(env.getProperty("startup.info.h2", Boolean::class.javaObjectType, true)).thenReturn(true)
        whenever(env.getProperty("startup.info.api-docs", Boolean::class.javaObjectType, true)).thenReturn(true)
        whenever(env.getProperty("startup.info.probe", Boolean::class.javaObjectType, true)).thenReturn(false)
        whenever(env.getProperty("spring.datasource.url", "jdbc:h2:mem:risk")).thenReturn("jdbc:h2:mem:risk")
        whenever<String?>(env.getProperty("startup.info.extra-paths[0]")).thenReturn(null)
        whenever<String?>(env.getProperty("startup.info.extra-paths")).thenReturn(null)
        whenever<String?>(env.getProperty("startup.info.related-urls[0]")).thenReturn(null)
        whenever<String?>(env.getProperty("startup.info.related-urls")).thenReturn(null)

        val out = captureStdout { logger.onApplicationEvent(event) }

        assertThat(out).contains("FinTechKotlinDemo Risk 後端已啟動")
        assertThat(out).contains("http://localhost:8082/actuator/health")
        assertThat(out).contains("╔")
        assertThat(out).doesNotContain("[UP]")
        assertThat(out).doesNotContain("[DOWN]")
    }

    /**
     * 【技巧】暫時換掉 `System.out` 以 UTF-8 緩衝區收集輸出，finally 一定還原。
     */
    private fun captureStdout(action: () -> Unit): String {
        val original = System.out
        val buffer = ByteArrayOutputStream()
        try {
            PrintStream(buffer, true, StandardCharsets.UTF_8).use { ps ->
                System.setOut(ps)
                action()
            }
        } finally {
            System.setOut(original)
        }
        return buffer.toString(StandardCharsets.UTF_8)
    }
}
