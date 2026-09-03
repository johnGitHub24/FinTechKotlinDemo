package com.fintech.demo.account.config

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
 *         Boolean 型 property 必須用 `Boolean::class.javaObjectType`，才能與正式碼的
 *         `getProperty(key, java.lang.Boolean, default)` 多載對上，否則 stub 不會命中。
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
        whenever(env.getProperty("startup.info.project-name", "FinTechKotlinDemo Account"))
            .thenReturn("FinTechKotlinDemo Account")
        whenever(env.getProperty("server.port", "8084")).thenReturn("8084")
        whenever(env.getProperty("startup.info.frontend", "none")).thenReturn("none")
        whenever(env.getProperty("startup.info.auth", Boolean::class.javaObjectType, false)).thenReturn(false)
        whenever(env.getProperty("startup.info.h2", Boolean::class.javaObjectType, true)).thenReturn(true)
        whenever(env.getProperty("startup.info.api-docs", Boolean::class.javaObjectType, true)).thenReturn(true)
        whenever(env.getProperty("startup.info.probe", Boolean::class.javaObjectType, true)).thenReturn(false)
        whenever(env.getProperty("spring.datasource.url", "jdbc:h2:mem:accountdb"))
            .thenReturn("jdbc:h2:mem:accountdb")
        whenever(env.getProperty("spring.h2.tcp.enabled", Boolean::class.javaObjectType, true)).thenReturn(true)
        whenever(env.getProperty("spring.h2.tcp.port", "9094")).thenReturn("9094")
        whenever(env.getProperty("fintech.redis.enabled", Boolean::class.javaObjectType, true)).thenReturn(true)
        whenever(env.getProperty("spring.data.redis.host", "localhost")).thenReturn("localhost")
        whenever(env.getProperty("spring.data.redis.port", "6379")).thenReturn("6379")
        whenever(env.getProperty("startup.info.extra-paths[0]")).thenReturn(null)
        whenever(env.getProperty("startup.info.extra-paths")).thenReturn(null)
        whenever(env.getProperty("startup.info.related-urls[0]")).thenReturn(null)
        whenever(env.getProperty("startup.info.related-urls")).thenReturn(null)

        val out = captureStdout { logger.onApplicationEvent(event) }

        assertThat(out).contains("FinTechKotlinDemo Account 後端已啟動")
        assertThat(out).contains("http://localhost:8084/actuator/health")
        assertThat(out).contains("jdbc:h2:tcp://localhost:9094/mem:accountdb")
        assertThat(out).contains("localhost:6379")
        assertThat(out).contains("╔")
        assertThat(out).doesNotContain("[UP]")
        assertThat(out).doesNotContain("[DOWN]")
    }

    private fun captureStdout(action: () -> Unit): String {
        val original = System.out
        val buffer = ByteArrayOutputStream()
        PrintStream(buffer, true, StandardCharsets.UTF_8).use { ps ->
            System.setOut(ps)
            try {
                action()
            } finally {
                System.setOut(original)
            }
        }
        return buffer.toString(StandardCharsets.UTF_8)
    }
}
