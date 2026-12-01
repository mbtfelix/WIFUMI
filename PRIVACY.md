# WIFUMI Privacy Policy & Network Transparency

WIFUMI is local-first, open-source software by **Zykrave**.

## What WIFUMI Never Collects
- Zero analytics, crash telemetry, advertising IDs, or behavioral tracking.
- Zero user accounts, cloud sync, or Google Play Services dependencies.
- Cloud backup of the local Room database and DataStore preferences is disabled by default (`allowBackup="false"` and explicit exclusion rules).

## Local Encrypted Storage
Speed test history, Wi-Fi scan snapshots, trusted device labels, and security event logs are stored strictly on your device in Room SQLite. Sensitive fields (public IPs, BSSIDs, MACs, custom device names, and network labels) are wrapped with Android Keystore AES-256-GCM. You can delete individual items or wipe all data anytime in **Settings**.

## External Endpoints
1. **Cloudflare Speed Test (`speed.cloudflare.com`):** User-initiated only — contacted when you run a Cloudflare speed test or tap *Check Public IP*.
2. **Measurement Lab NDT7 (`locate.measurementlab.net` & `*.measurement-lab.org`):** User-initiated only — contacted after you select M-Lab NDT7 and explicitly accept the open-data IP publication disclosure.
3. **Connectivity Check (`connectivitycheck.gstatic.com/generate_204`):** User-initiated only — contacted when you run Network Diagnostics to distinguish internet access from captive portals.
4. **Public DNS Resolvers (`1.1.1.1`, `8.8.8.8`, `9.9.9.9`, `94.140.14.14` & their DoH endpoints):** User-initiated only — contacted when you run DNS Tools or Security Audit.
5. **GitHub Releases API (`api.github.com/repos/Zykrave/WIFUMI/releases`):** Optional update check — contacted at most once every 24 hours on launch while *Check for updates automatically* is enabled in **Settings > Updates** (or whenever you tap *Check for updates*). Uses an unauthenticated HTTPS `GET` request with `User-Agent: WIFUMI-Android/<version>`. GitHub sees your standard IP address and that User-Agent string; WIFUMI sends zero personal data, accounts, or device identifiers. Turning off *Check for updates automatically* stops all launch requests completely. Builds compiled with `-PupdateCheckerEnabled=false` (e.g. for F-Droid) disable this feature entirely.
6. **GitHub Release Downloads (`github.com/Zykrave/WIFUMI/releases/...`):** User-initiated only — contacted only when you explicitly tap *Download update* or *View on GitHub* to download the signed APK and optional `.sha256` verification file.
7. **Custom Server URLs:** User-initiated only — contacted only if you enter them in Settings > Advanced and run a custom speed test.
