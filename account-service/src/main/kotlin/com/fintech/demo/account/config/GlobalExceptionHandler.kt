package com.fintech.demo.account.config

import com.fintech.demo.account.common.BusinessException
import com.fintech.demo.account.common.NotFoundException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * 【職責】統一例外 → HTTP 狀態與 JSON body。
 * 【技巧】`mapOf` 取代 `Map.of`；`message` 為可空，以 `orEmpty()` 收斂避免 body 組裝時 NPE。
 * 【概念】用例外類型區分 404／400，比回傳 null 更明確。
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException::class)
    fun notFound(ex: NotFoundException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(mapOf("error" to ex.message.orEmpty()))

    @ExceptionHandler(BusinessException::class)
    fun business(ex: BusinessException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(mapOf("error" to ex.message.orEmpty()))

    @ExceptionHandler(IllegalArgumentException::class)
    fun illegal(ex: IllegalArgumentException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(mapOf("error" to ex.message.orEmpty()))
}
