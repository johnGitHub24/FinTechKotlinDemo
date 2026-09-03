# Testing — FinTechKotlinDemo

> EOS 權威檔名：`docs/testing.md`（對齊 TradingRDBS 金樣）。  
> 詳表與 Fixture：[`測試與CI.md`](測試與CI.md) · HTML：[`architecture/testing.html`](architecture/testing.html)

## 入口

```powershell
.\scripts\check.ps1
```

= `gradlew check` = 各模組 unit + `@Tag("integration")`（同 `src/test`，無獨立 sourceSet）

## Case 成對（摘要）

| Case ID | 行為 | 單元 | 整合 |
|---------|------|------|------|
| AUTH-001～003 | 登入／401／缺欄 | AuthServiceTest、LoginRequestValidationTest | AuthApiIntegrationTest |
| ORDER-001～008 | 下單／冪等／風控／取消／分頁 | TradingServiceTest、CreateOrderRequestValidationTest | OrderApiIntegrationTest |
| SEC-001／JWT-001～002 | Token | JwtTokenProviderTest | Order／Account API |
| RISK-001～003 | 風控 | RiskServiceTest | RiskApiIntegrationTest |
| ACCOUNT-001～002／LEDGER-001～004 | 帳戶／入帳 | AccountLedgerServiceTest | AccountApiIntegrationTest |
| FLOW-001～007 | 種子／RBAC／成交 | TradingServiceTest | TradingFlowIntegrationTest |
| GW-004～005 | 限流 | RateLimitWebFilterTest | GatewayRateLimitIntegrationTest |
| STALE-001 | 逾時取消 | StaleOrderServiceTest | InternalJobApiIntegrationTest |

Fixture：`docs/test-data/` · 載入器 `DemoTestFixtures`（common testFixtures）

## Demo-ready

多服務 Demo 走 `demo/`（`開啟Demo.cmd`），**不是** TradingRDBS 同埠 SVP。  
本機 L1：`.\gradlew.bat :order-service:bootRun`（**勿**綠箭頭）→ http://localhost:8081
