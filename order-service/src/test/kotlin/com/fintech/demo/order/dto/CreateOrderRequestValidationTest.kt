package com.fintech.demo.order.dto

import com.fintech.demo.order.domain.OrderSide
import jakarta.validation.Validation
import jakarta.validation.Validator
import jakarta.validation.ValidatorFactory
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.math.BigDecimal

/**
 * 【職責】單元測試 CreateOrderRequest 的 Bean Validation，與 ORDER HTTP Case 成對。
 * 【技巧】純 Validator（無 Spring 容器）；`@BeforeAll`／`@AfterAll` 需放在 companion object 並加 `@JvmStatic`。
 * 【概念】進 MockMvc 前先鎖住 DTO 規則，失敗成本更低。
 */
@Tag("unit")
class CreateOrderRequestValidationTest {

    private fun valid(): CreateOrderRequest {
        val request = CreateOrderRequest()
        request.clientOrderId = "fixture-order-001"
        request.symbol = "AAPL"
        request.side = OrderSide.BUY
        request.quantity = 1
        request.price = BigDecimal("150.00")
        return request
    }

    /**
     * CASE ORDER-001：Given 合法請求，When 驗證，Then 無違規。
     */
    @Test
    fun ORDER_001_validRequest_hasNoViolations() {
        assertThat(validator.validate(valid())).isEmpty()
    }

    /**
     * CASE ORDER-003：Given 缺 clientOrderId，When 驗證，Then 有對應違規。
     */
    @Test
    fun ORDER_003_missingClientOrderId_hasViolation() {
        val request = valid()
        request.clientOrderId = null
        val violations = validator.validate(request)
        assertThat(violations).anyMatch { it.propertyPath.toString() == "clientOrderId" }
    }

    /**
     * CASE ORDER-004：Given quantity 小於 1，When 驗證，Then 有對應違規。
     */
    @Test
    fun ORDER_004_invalidQuantity_hasViolation() {
        val request = valid()
        request.quantity = 0
        val violations = validator.validate(request)
        assertThat(violations).anyMatch { it.propertyPath.toString() == "quantity" }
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
