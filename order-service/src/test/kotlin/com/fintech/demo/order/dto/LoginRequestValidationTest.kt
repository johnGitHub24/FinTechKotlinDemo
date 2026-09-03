package com.fintech.demo.order.dto

import jakarta.validation.Validation
import jakarta.validation.Validator
import jakarta.validation.ValidatorFactory
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test

/**
 * 【職責】單元測試 LoginRequest Bean Validation，與 AUTH-003 HTTP 成對。
 * 【技巧】純 Validator，不啟動 Spring；違規欄位以 `map` 取出路徑後比對，避免 AssertJ 多載歧義。
 * 【概念】缺欄位應在進入 AuthService 前被擋下。
 */
@Tag("unit")
class LoginRequestValidationTest {

    /**
     * CASE AUTH-003：Given 未填 username／password，When 驗證，Then 兩者皆有違規。
     */
    @Test
    fun AUTH_003_missingRequired_hasViolations() {
        val request = LoginRequest()
        val violations = validator.validate(request)
        assertThat(violations).isNotEmpty()
        assertThat(violations.map { it.propertyPath.toString() })
            .contains("username", "password")
    }

    companion object {

        private lateinit var factory: ValidatorFactory
        private lateinit var validator: Validator

        @BeforeAll
        @JvmStatic
        fun init() {
            factory = Validation.buildDefaultValidatorFactory()
            validator = factory.validator
        }

        @AfterAll
        @JvmStatic
        fun close() {
            factory.close()
        }
    }
}
