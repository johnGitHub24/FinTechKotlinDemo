package com.fintech.demo.common.dto

/**
 * 【職責】通用分頁回應（對齊 TradingPagingList／TradingCRUD）。
 * 【技巧】外層與巢狀 [PageMeta] 皆為 `data class`；`companion object` + `@JvmStatic`
 *         提供集中組裝的 `of` 工廠，並保留 Java 端 `PageResponse.of(...)` 的靜態呼叫寫法。
 * 【概念】為何不可變？分頁回應是查詢當下的快照（API 回應契約），避免組完後被改 data／meta。
 *         對照：JPA Entity、需 setter 的 Request → 一般 class + `var`。
 */
data class PageResponse<T>(val data: List<T>, val meta: PageMeta) {

    companion object {
        @JvmStatic
        fun <T> of(data: List<T>, page: Int, size: Int, total: Long): PageResponse<T> =
            PageResponse(data, PageMeta.of(page, size, total))
    }

    /**
     * 【職責】分頁中繼資料。
     * 【技巧】巢狀 `data class`；Java 端型別名維持 `PageResponse.PageMeta`。
     * 【概念】meta 同樣是不可變值物件，與 data 同屬 API 契約。
     */
    data class PageMeta(val page: Int, val size: Int, val total: Long) {
        companion object {
            @JvmStatic
            fun of(page: Int, size: Int, total: Long): PageMeta = PageMeta(page, size, total)
        }
    }
}
