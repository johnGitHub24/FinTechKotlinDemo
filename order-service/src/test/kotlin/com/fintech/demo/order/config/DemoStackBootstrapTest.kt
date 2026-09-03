package com.fintech.demo.order.config

import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * 【職責】驗證能從工作目錄解析到 demo/ensure-demo-links.ps1（IntelliJ／Gradle 啟動前提）。
 * 【技巧】`resolveEnsureScript` 回傳 `Path?`，斷言後以 `!!` 取值。
 */
class DemoStackBootstrapTest {

    @Test
    fun resolveEnsureScript_findsRepoScript() {
        val script = DemoStackBootstrap.resolveEnsureScript()
        assertNotNull(script, "應找得到 demo/ensure-demo-links.ps1")
        assertTrue(Files.isRegularFile(script!!), script.toString())
        assertTrue(script.fileName.toString() == "ensure-demo-links.ps1")
    }
}
