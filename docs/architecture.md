# Architecture — FinTechKotlinDemo

> EOS 權威檔名：`docs/architecture.md`（對齊 TradingRDBS 金樣）。  
> 圖文詳述：[`architecture/architecture.html`](architecture/architecture.html) · 藍圖 SPA：http://localhost:5173/blueprint

## 一句話

Kotlin 多模組交易 Demo：行為對齊 Java `FinTechDemo`；建置對齊 EOS `templates/kotlin/` 與 `TradingRDBS`／`TradingKotlinDemo`（Gradle `bootRun`、勿綠箭頭）。

## 模組與埠

| 模組 | 埠 | 職責 |
|------|-----|------|
| gateway | 8080 | Spring Cloud Gateway MVC、限流 |
| order-service | 8081 | JWT／下單／風控 Feign／Kafka |
| risk-service | 8082 | 風控檢查 |
| job-service | 8083 | 逾時取消排程 |
| account-service | 8084 | 帳戶／持倉／Redis |
| frontend | 5173 | Vue 3 前台／後台／藍圖 |

語言：`src/main/kotlin` · 主類 `companion object` + `@JvmStatic main`。
