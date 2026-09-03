# IntelliJ 啟動 FinTechKotlinDemo

> 權威：EngineeringOS `eos-minimal/knowledge/intellij-bootRun-portable.md`  
> 多模組行為對齊 `FinTechDemo`；Kotlin 啟動習慣對齊 `TradingKotlinDemo`／`TradingRDBS`。

## 使用

Run 下拉選 **order-service bootRun (Gradle)** — **必須是 Gradle `bootRun`**，不是 `java.exe + idea_rt.jar`。

| 模組 | Gradle task | 埠 |
|------|-------------|-----|
| gateway | `:gateway:bootRun` | 8080 |
| order-service | `:order-service:bootRun` | 8081 |
| risk-service | `:risk-service:bootRun` | 8082 |
| job-service | `:job-service:bootRun` | 8083 |
| account-service | `:account-service:bootRun` | 8084 |

本機 Demo 預設先開 **order-service :8081**；全棧見 `.\開啟Demo.cmd`。

## 必要設定（一次）

1. **File → Project Structure → Project SDK** = JDK **21**
2. **Settings → Build, Execution, Deployment → Build Tools → Gradle**
   - **Build and run using:** **Gradle**
   - **Run tests using:** **Gradle**
   - **Gradle JVM:** Project SDK
3. 執行：`.\scripts\fix-intellij-run.ps1`

## 0xC0000005 / idea_rt.jar

1. **Run → Edit Configurations…** → 刪除 **Spring Boot** 類型的 `*Application`（保留 **Gradle** 項）
2. 勿對 `*Application.kt` 綠箭頭
3. 再跑 `.\scripts\fix-intellij-run.ps1`

## 埠占用

```powershell
netstat -ano | findstr ":8081"
Stop-Process -Id <PID> -Force
```
