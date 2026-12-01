# WIFUMI Architecture

WIFUMI follows **MVVM + Clean Architecture** with constructor-based dependency injection (`WifumiAppContainer`) and zero proprietary SDKs:

- **Presentation (`ui.theme`, `ui.components`, `ui.screens`, `ui.viewmodel`):** Jetpack Compose UI implementing the Cream Ink v1.1 design system (Light / Warm Dark / AMOLED, bundled Manrope typography, Orbital Flux & Chronos Radial Canvas gauges, floating Corner-Notch bottom navigation) driven by reactive `StateFlow`s from `WifumiViewModel`.
- **Domain (`domain.model`, `domain.math`):** Pure Kotlin measurement math (`SpeedMath`), Wi-Fi band/channel congestion analysis (`WifiChannelAnalyzer`), bundled offline IEEE OUI lookup (`OuiDatabase`), and defensive security/privacy grading (`SecurityGrader`).
- **Data & Services (`data.local`, `data.network`, `data.repository`, `data.export`, `service`):** Room SQLite + Android Keystore AES-256-GCM encryption, DataStore Preferences, OkHttp multi-stream & WebSocket speed providers (Cloudflare, M-Lab NDT7, Custom), Android system `ConnectivityManager`/`WifiManager`/`NsdManager` wrappers, `PdfDocument`/CSV/JSON report exporter, opt-in foreground `SignalMonitorService`, and opt-in WorkManager `ScheduledSpeedTestWorker`.
