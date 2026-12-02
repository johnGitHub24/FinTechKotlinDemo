# FinTechKotlinDemo — 專案規則（薄）

繼承：EngineeringOS eos-minimal @ **0.1.29**
公版：`EngineeringOS/eos-minimal/` · `knowledge/apply-workspace.md`
模板：`templates/kotlin/` + `templates/spring-boot/`
權威：[FinTechKotlinDemo-SPEC.md](FinTechKotlinDemo-SPEC.md)

## 與公版差異

- Ports：Gateway `8080` · order `8081` · risk `8082` · job `8083` · account `8084` · Vue `5173`
- Framework：Spring Boot 3.2 · **Kotlin** · 多模組
- Pure：`.\scripts\check.ps1` → `.\gradlew.bat :order-service:bootRun`
- Demo：`.\開啟Demo.cmd`／`.\開啟K8sDemo.cmd`
- 行為對齊 `FinTechDemo`；建置對齊 EOS Kotlin／`TradingRDBS` 金樣習慣（Gradle bootRun、勿綠箭頭）
- **機密＝`.env`：** `env.example`＋`scripts/init-env.ps1`；`bootRun` 自動 `initEnv`；yml／compose 無機密預設；K8s 由 `start-k8s-demo.ps1` 建 Secret `fintech-secrets`（EOS `security.md` §機密與 `.env` SOP）

## 註解

- comment_verbosity: **detailed**

## Git Remote

- `johnGitHub24`；規範見 eos `專案上船-GitHub.md`
