package com.fintech.demo.support

import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * 【職責】測試用 JSON fixture 載入器：從 `docs/test-data/{category}/{caseId}.json` 讀取。
 * 【技巧】Kotlin `object` + `@JvmStatic`：語言層即為單例（免 private 建構子），同時保留
 *         Java 測試 `DemoTestFixtures.loadJson(...)` 的靜態呼叫寫法。
 *         自 `user.dir` 向上尋找含 `docs/test-data` 的專案根（多模組 Gradle 相容）。
 * 【概念】把案例資料與測試程式分離，同一份 JSON 可對照規格書 Case ID（對齊 TradingCRUD CrudTestFixtures）。
 * 【邊界】不負責解析／斷言，只回傳字串內容。
 */
object DemoTestFixtures {

    /** 【概念】向上回溯的層數上限，避免在非預期工作目錄下無限往上找。 */
    private const val MAX_LOOKUP_DEPTH = 8

    /**
     * 【職責】載入指定分類與 Case ID 的 JSON 字串。
     * 【技巧】路徑相對專案根 `docs/test-data/...`。
     * 【概念】Case ID 與檔名對齊（如 ORDER-001-SUCCESS），方便追蹤規格與簡報。
     *
     * @param category 子目錄（auth／order／risk／account）
     * @param caseId   不含副檔名的案例檔名
     * @return JSON 字串
     */
    @JvmStatic
    fun loadJson(category: String, caseId: String): String {
        val path = resolveFixture(category, caseId)
        return try {
            Files.readString(path)
        } catch (e: IOException) {
            throw UncheckedIOException("Cannot load fixture: $category/$caseId @ $path", e)
        }
    }

    private fun resolveFixture(category: String, caseId: String): Path {
        val relative = Paths.get("docs", "test-data", category, "$caseId.json")
        // 細節：從目前工作目錄逐層往上找，讓「根目錄 gradlew」與「模組目錄執行」都能命中
        var dir: Path? = Paths.get("").toAbsolutePath().normalize()
        var depth = 0
        while (depth < MAX_LOOKUP_DEPTH && dir != null) {
            val candidate = dir.resolve(relative)
            if (Files.isRegularFile(candidate)) {
                return candidate
            }
            dir = dir.parent
            depth++
        }
        val fallback = Paths.get("").toAbsolutePath().normalize().resolve(relative)
        if (Files.isRegularFile(fallback)) {
            return fallback
        }
        throw UncheckedIOException(
            IOException("Fixture not found: $relative (searched from ${Paths.get("").toAbsolutePath()})")
        )
    }
}
