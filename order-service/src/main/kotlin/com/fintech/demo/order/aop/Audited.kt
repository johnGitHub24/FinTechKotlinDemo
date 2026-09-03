package com.fintech.demo.order.aop

/**
 * 【職責】標記需要寫入審計日誌的業務方法。
 * 【技巧】由 [TradingAuditAspect] 攔截；`action` 寫入 audit 表。
 * 【概念】AOP 把「記一筆誰做了什麼」橫切出去，避免每個 Service 手動重複。
 *
 * @property action 審計動作代碼，例如 ORDER_CREATED／ORDER_EXECUTE。
 */
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class Audited(val action: String)
