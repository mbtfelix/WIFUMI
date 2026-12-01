<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="WIFUMI logo" width="112" />

# WIFUMI

**Calm, honest network tools for Android.**

Speed tests · Wi-Fi analyzer · Diagnostics · DNS tools · Security checks

[![Release](https://img.shields.io/github/v/release/Zykrave/WIFUMI?style=flat-square&color=0E9F8E&label=release)](https://github.com/Zykrave/WIFUMI/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/Zykrave/WIFUMI/ci.yml?branch=main&style=flat-square&label=build)](https://github.com/Zykrave/WIFUMI/actions/workflows/ci.yml)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-1A1714?style=flat-square)](LICENSE)
[![Min SDK](https://img.shields.io/badge/Android-7.0%2B-0E9F8E?style=flat-square&logo=android&logoColor=white)](#requirements)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-6E665B?style=flat-square&logo=kotlin&logoColor=white)](#tech-stack)

[**Download APK**](https://github.com/Zykrave/WIFUMI/releases/latest) · [Report a bug](https://github.com/Zykrave/WIFUMI/issues/new?template=bug_report.md) · [Request a feature](https://github.com/Zykrave/WIFUMI/issues/new?template=feature_request.md)

</div>

---

## Why WIFUMI?

- **No ads, no trackers, no account.** Free and open source, with no paywalled features.
- **Real numbers only.** Every result comes from bytes actually transferred, timed with a monotonic clock. Nothing is simulated.
- **Local-first.** Your history, scans, and reports stay on your device, encrypted with the Android Keystore.
- **Honest about Android limits.** If Android doesn't expose something, the app tells you instead of guessing.

<!--
## Screenshots

| Home | Speed test | Analyzer | Tools |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home.png" width="200"/> | <img src="docs/screenshots/speed.png" width="200"/> | <img src="docs/screenshots/analyzer.png" width="200"/> | <img src="docs/screenshots/tools.png" width="200"/> |
-->

## Features

### ⚡ Speed test
- Download and upload speed, idle and loaded latency, jitter, packet loss, and DNS time
- Providers: **Cloudflare** (default), **M-Lab NDT7** (with an open-data notice), or your own server
- Two speedometer styles: **Orbital Flux** and **Chronos Radial**
- Ratings for gaming, streaming (HD/4K/8K), video calls, and browsing
- Warns you before running a test on mobile data

### 📶 Wi-Fi analyzer
- Nearby networks with signal, channel, width, band (2.4/5/6 GHz), security, and vendor
- Channel congestion graphs and best-channel suggestions
- Live signal meter with history graph and weak-signal alerts

### 🧰 Network tools
- **Connected devices**: LAN discovery via TCP, mDNS, SSDP, and reverse DNS
- **Diagnostics**: separate checks for Wi-Fi, gateway, and real internet access
- **DNS tools**: benchmark Cloudflare, Google, Quad9, and AdGuard, plus DNSSEC and DoH/DoT checks
- **Router info**: IPv4/IPv6, gateway, DHCP, link speed, Wi-Fi standard

### 🛡️ Security & privacy center
- Wi-Fi encryption audit (Open, WEP, WPA, WPA2, WPA3, OWE)
- Signs of gateway or DNS changes, rogue access points, and DNS hijacking
- Every finding is labeled **Indicator**, **Suspicion**, or **Confirmed**
- VPN, Private DNS, and HTTPS checks with practical hardening guides

### 📊 History & reports
- Compare tests over time, by network, or by connection type
- Export CSV, JSON, or PDF reports with redaction for IP, BSSID, and device names

### 🎨 Design
- Built with the **Cream Ink** design system: light, dark, and AMOLED themes
- Navigation bar hides while scrolling
- Reduced-motion support and screen-reader friendly gauges

### 🔄 Built-in updates
- Checks GitHub Releases at most once a day and shows a popup when a new version is out
- Downloads and verifies the APK, then hands it to the system installer
- Can be turned off in settings

## Installation

1. Open the [latest release](https://github.com/Zykrave/WIFUMI/releases/latest).
2. Download `WIFUMI-vX.Y.Z-universal.apk`.
3. Open the file and allow installs from your browser or file manager if Android asks.

Optional: check the download against the `.sha256` file attached to the release:

```bash
sha256sum -c WIFUMI-vX.Y.Z-universal.apk.sha256
```

## Requirements

| | |
|---|---|
| **Android** | 7.0 (API 24) or newer |
| **Internet** | Needed for speed tests, public IP lookup, and update checks |
| **Google Play Services** | Not required |

## Permissions

| Permission | Why | When |
|---|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Speed tests and connectivity checks | Always |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE` | Read Wi-Fi info and request scans | Always |
| `NEARBY_WIFI_DEVICES` | Wi-Fi scanning on Android 13+ (`neverForLocation`) | Only when you open the analyzer |
| `ACCESS_FINE_LOCATION` | Wi-Fi scanning on Android 7–12 (Android requires it) | Only when you open the analyzer |
| `POST_NOTIFICATIONS` | Alerts and test-complete notifications | Only if you enable them |
| `FOREGROUND_SERVICE` | Live signal monitor | Only if you turn it on |
| `REQUEST_INSTALL_PACKAGES` | Install app updates you choose to download | Only when updating |

> **Speed tests never ask for location.** Nothing runs in the background unless you turn it on.

## Privacy

WIFUMI has no analytics, no crash reporting, and no ads. It contacts only:

- The speed-test provider you pick (Cloudflare, M-Lab, or a custom server)
- DNS test domains during DNS checks
- GitHub, to check for and download updates

The full list, with reasons, is in the app (**Tools → What WIFUMI Sends**) and in [PRIVACY.md](PRIVACY.md).

## Tech stack

- **Kotlin** + **Jetpack Compose** (Material 3, re-themed)
- MVVM + clean architecture (`data` / `domain` / `ui`)
- Coroutines and Flow
- Room, DataStore, and Android Keystore encryption
- OkHttp + kotlinx.serialization
- WorkManager (user-enabled scheduled tests only)

More detail is in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/METHODOLOGY.md](docs/METHODOLOGY.md).

## Building from source

Requires **JDK 21** and the Android SDK (or just Android Studio).

```bash
git clone https://github.com/Zykrave/WIFUMI.git
cd WIFUMI
./gradlew :app:assembleDebug        # build a debug APK
./gradlew :app:testDebugUnitTest    # run unit tests
```

The APK is saved to `app/build/outputs/apk/debug/`.

To build without the update checker (for example, for F-Droid):

```bash
./gradlew :app:assembleRelease -PupdateCheckerEnabled=false
```

<details>
<summary><b>Maintainers: signing and publishing releases</b></summary>

### One-time setup

1. Create a release keystore. Back it up somewhere safe. If you lose it, existing users can't update in place.
   ```bash
   keytool -genkeypair -v -keystore release.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Encode it:
   ```bash
   base64 -w 0 release.jks > release.jks.b64
   ```
3. In **Settings → Secrets and variables → Actions**, add:

   | Secret | Value |
   |---|---|
   | `KEYSTORE_BASE64` | Contents of `release.jks.b64` |
   | `STORE_PASSWORD` | Keystore password |
   | `KEY_PASSWORD` | Key password |
   | `KEY_ALIAS` | Key alias (optional, defaults to `upload`) |

### Publishing a release

1. In `app/build.gradle.kts`, increase `versionCode` by 1 and set the new `versionName`.
2. Commit, then tag and push:
   ```bash
   git tag v1.0.1
   git push origin v1.0.1
   ```
3. GitHub Actions checks the tag and version code, builds the signed APK and its `.sha256` file, and publishes the release. Installed apps then show the update popup.

### Local signed build

```bash
export KEYSTORE_PATH=/path/to/release.jks STORE_PASSWORD=... KEY_PASSWORD=... KEY_ALIAS=upload
./gradlew :app:assembleRelease
```

Without these variables, `assembleRelease` builds an unsigned APK.

</details>

## Contributing

Bug reports, ideas, and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md) first. To report a security issue privately, see [SECURITY.md](SECURITY.md).

## License

```
Copyright (C) 2026 Zykrave (https://github.com/Zykrave)

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.
```

See [LICENSE](LICENSE) for the full text.

<div align="center">
<br/>
<sub>Made by <a href="https://github.com/Zykrave">Zykrave</a></sub>
</div>
