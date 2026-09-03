package com.fintech.demo.order.config

import com.fintech.demo.order.common.BusinessException
import com.fintech.demo.order.common.NotFoundException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * 【職責】統一 API 錯誤回應。
 * 【技巧】以例外型別對映 HTTP 狀態，body 統一為 `{"error": "..."}`。
 * 【概念】用例外類型區分 404／400，比回傳 null 更明確。
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    /**
     * 【職責】將找不到資源的業務例外轉為 404 回應。
     * 【技巧】保留例外訊息於統一 error payload。
     * 【概念】HTTP 狀態碼把資源不存在與輸入錯誤清楚區分。
     */
    @ExceptionHandler(NotFoundException::class)
    fun notFound(ex: NotFoundException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(mapOf("error" to ex.message.orEmpty()))

    /**
     * 【職責】將可預期的業務規則違反轉為 422 回應。
     * 【技巧】使用 Unprocessable Entity 表示 JSON 格式正確但不符合交易規則。
     * 【概念】例外到 HTTP 的映射讓 Service 可專注業務語意。
     */
    @ExceptionHandler(BusinessException::class)
    fun business(ex: BusinessException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(mapOf("error" to ex.message.orEmpty()))

    /**
     * 【職責】將帳密失敗統一轉為不洩漏帳號存在性的 401 回應。
     * 【技巧】固定錯誤文字，不回傳底層驗證細節。
     * 【概念】登入錯誤應避免提供可用於帳號枚舉的資訊。
     */
    @ExceptionHandler(BadCredentialsException::class)
    fun badCredentials(ex: BadCredentialsException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(mapOf("error" to "invalid username or password"))

    /**
     * 【職責】將 Bean Validation 失敗轉為可讀的 400 回應。
     * 【技巧】取第一個欄位錯誤組成精簡 error payload。
     * 【概念】輸入格式驗證在進入業務服務前就應被拒絕。
     */
    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun validation(ex: MethodArgumentNotValidException): ResponseEntity<Map<String, String>> {
        val msg = ex.bindingResult.fieldErrors.firstOrNull()
            ?.let { "${it.field} ${it.defaultMessage}" }
            ?: "validation failed"
        return ResponseEntity.badRequest().body(mapOf("error" to msg))
    }

    /**
     * 【職責】將不合法參數轉為 400 回應。
     * 【技巧】沿用統一 Map error 契約。
     * 【概念】一致錯誤模型可降低前端處理各端點失敗的複雜度。
     */
    @ExceptionHandler(IllegalArgumentException::class)
    fun badRequest(ex: IllegalArgumentException): ResponseEntity<Map<String, String>> =
        ResponseEntity.badRequest().body(mapOf("error" to ex.message.orEmpty()))
}
