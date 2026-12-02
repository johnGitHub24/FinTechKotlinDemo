# FinTechKotlinDemo — 專案規則（薄）

繼承：EngineeringOS eos-minimal @ **0.1.29**
公版：`EngineeringOS/eos-minimal/` · `knowledge/apply-workspace.md`
模板：`templates/kotlin/` + `templates/spring-boot/`（Pure 腳本；多模組對齊 FinTechDemo 行為）
權威：[FinTechKotlinDemo-SPEC.md](FinTechKotlinDemo-SPEC.md)（[`docs/guides/spec.html`](docs/guides/spec.html)）
Java 對照金樣行為：`FinTechDemo`；Kotlin／路徑 A 建置對照：`TradingKotlinDemo`／`TradingRDBS`

## 目錄分工

| 目錄 | 用途 | 其他專案？ |
|------|------|------------|
| `scripts/` | **Pure** — JDK 21 → check／bootRun | 可對齊 |
| `demo/` | LOOP／pipeline／doctor（腳本目錄見 `demo/README.md`） | 否 |
| `docs/tools/` | 文件伺服／HTML | 否 |
| 隱藏檔 `.*` | 本機 only | **不上 git**（僅 `.gitignore`） |

## 與公版差異

- Ports：Gateway `8080` · order `8081` · risk `8082` · job `8083` · account `8084` · Vue `5173`
- 業務 MS ≥3：order／risk／account；Gateway；Kafka＋Redis（demo）
- Framework：Spring Boot 3.2 · **Kotlin** · JPA · Security(JWT)
- Frontend：Vue 3；DB：H2
- **Compose／Kafka／kind 前先開 Docker Desktop**（SPEC §3.1）
- Pure：`.\scripts\check.ps1` → `.\gradlew.bat :order-service:bootRun`
- Demo：`.\開啟Demo.cmd`（本機）／`.\開啟K8sDemo.cmd`（kind；擇一）
- optional-frontend：yes
- 本機 Demo：IntelliJ／Gradle `bootRun`（**勿**對 `*Application.kt` 綠箭頭）
- **機密＝`.env`：** 根目錄 `env.example`（進 git）＋`scripts/init-env.ps1`；`bootRun`／`demo\*.ps1`（經 `platform-env.ps1`）自動產生並載入；各服務 yml 以 `${APP_JWT_SECRET}`／`${FINTECH_JOB_TOKEN}`／`${DEMO_USER_PASSWORD}` 引用且無預設；compose 讀 `.env`、K8s 由 `start-k8s-demo.ps1` 建 Secret `fintech-secrets`；測試以根 `build.gradle` 的 `testEnv` 注入假值（EOS `security.md` §機密與 `.env` SOP）

## 本專案專屬

- Domain：與 FinTechDemo 行為一致（前台下單／後台查詢／JWT＋RBAC／Gateway／MS／Kafka）
- 學習入口：[docs/index.html](docs/index.html) · `.\docs\tools\serve-docs.ps1`
- EOS 文件入口：`docs/testing.md`／`docs/architecture.md`／`docs/驗證設計.md`／`docs/資料庫設計.md`
- 黃金對照：`eos-minimal/knowledge/golden-project.md`（FinTechDemo＝多服務；RDBS／KotlinDemo＝路徑 A）

## 註解

- comment_verbosity: **detailed**

## Git Remote

- `johnGitHub24`；規範見 eos `專案上船-GitHub.md`

## 回寫

→ `EngineeringOS/eos-minimal/feedback/SYNC_LOG.md`
