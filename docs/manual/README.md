# FinTechKotlinDemo 操作手冊（自動截圖 · EOS 機制 5）

由 FinTechDemo `docs/manual` 改編（行為與埠號相同：Vite :5173＋order :8081／risk :8082／account :8084）。**不進** `scripts/check.ps1`。

## 產生

```powershell
.\開啟Demo.cmd                 # 或至少 order／risk／account bootRun ＋ Vite :5173
.\docs\run-manual.ps1          # 或 -Headed／-Open／-InstallDeps
```

手冊由 Vite `vite-manual-docs.js` 從 `docs/manual` 直接服務為 `/manual/操作手冊.html`（頂欄「操作手冊」按鈕，緊接「名詞小辭典」之後）。

## 與 FinTechDemo 的差異

- 前台尚無 hover 呼叫鏈（無 `code-trace.json`／`CodeTraceTip`），故劇本不含「滑過按鈕看程式進入點」章節、不設 `traceKey`；`build-manual.mjs` 在缺檔時降級為空表。
- 登入頁沒有「操作手冊」連結（只有頂欄按鈕）。
- 前台已補 `data-testid`（`nav-*`、`btn-create`、`btn-execute`、`btn-cancel`、`status-cell`）供劇本使用。