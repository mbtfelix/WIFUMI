# Contributing to WIFUMI

Contributions are welcome under the terms of the GNU GPL v3.0 license.

1. Keep WIFUMI 100% free, open-source, tracker-free, and F-Droid compatible (no proprietary SDKs or Play Services).
2. Preserve Cream Ink v1.1 visual discipline and real-measurement honesty (never mock or fabricate metrics).
3. Run unit & Robolectric tests before submitting a PR:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:assembleDebug
   ```
