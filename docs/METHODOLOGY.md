# WIFUMI Measurement & Scoring Methodology

## 1. Throughput Calculation
All throughput figures are calculated strictly from real bytes transferred and monotonic `System.nanoTime()` intervals:
- `Mbps = (bytesTransferred * 8.0) / (elapsedNanos / 1e9) / 1e6`
- Exact unit conversions: `1 MB/s = 8 Mbps`, `1 Mbps = 1000 Kbps`, `1 Gbps = 1000 Mbps`.
- Initial TCP slow-start warm-up samples (first 15% of each transfer window) are excluded from final summary statistics, while all raw timed samples are preserved locally for auditing.
- Unstable run detection flags tests where post-warmup coefficient of variation (`stdDev / mean`) exceeds 38% across >= 4 samples.

## 2. Latency, Jitter & Loaded Latency
- **Idle Ping:** Median RTT of post-warmup probes prior to bulk transfer.
- **Jitter:** Mean absolute difference between consecutive RTT samples (`mean(|rtt[i] - rtt[i-1]|)`).
- **Loaded Latency (Bufferbloat):** Concurrent RTT probes issued while download and upload streams are saturated.

## 3. Internet Quality Score (0–100)
- Download capacity: up to 35 pts
- Upload capacity: up to 20 pts
- Idle latency: up to 20 pts (`<= 15 ms` full credit, `>= 200 ms` 0 pts)
- Jitter: up to 15 pts (`<= 3 ms` full credit, `>= 50 ms` 0 pts)
- Stability & packet loss: up to 10 pts

## 4. Security & Privacy Inspection Limits
- Findings are explicitly tagged as **Indicator**, **Suspicion**, or **Confirmed**.
- Android 10+ restricts access to `/proc/net/arp` and peer MAC addresses; WIFUMI discloses this limitation and never fabricates MAC addresses.
- Strong Wi-Fi encryption (such as WPA3) reduces over-the-air risk but never proves a network is completely safe.
