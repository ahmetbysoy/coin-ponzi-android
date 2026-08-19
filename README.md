# Ramazan Flow — Android

Native, read-only BTC/USDT market-microstructure terminal built with Kotlin and Jetpack Compose. Runtime data comes directly from public exchange WebSockets; the app does not generate synthetic prices and does not place orders.

## Current vertical slice

- Kotlin 2.1 and Jetpack Compose Material 3
- Two real spot feeds: Binance and Bybit
- Exact fixed-point decimal parsing; no `Double` in financial calculations
- Overflow-safe `mulDivFloor` with `BigInteger` fallback
- Adapter actor with separate lossless control and bounded raw-data channels
- Generation guards, stale-stream detection and exponential reconnect
- Validation, deduplication and 20 ms micro-batching
- Bounded single-writer analytics actor
- Rolling one-hour second windows
- 60 logarithmic trade-size buckets and seven human-readable tiers
- Rolling VWAP, flow imbalance, velocity and large-print tape
- Lifecycle-aware, animated Compose Canvas
- Room persistence for one-second aggregates
- DataStore preferences foundation
- Phone and tablet layouts

## Modules

```text
app
core:common
core:model
core:network
core:database
core:preferences
domain:analytics
data:market
feature:terminal
```

## Build

Requirements: JDK 17 and Android SDK 35.

```bash
./gradlew :app:assembleDebug
```

APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## CI / APK artifact

`.github/workflows/android-apk.yml` runs on every push and pull request:

1. Exact-math, rolling-window and fixture parser tests
2. Android lint
3. Debug APK build
4. APK and lint-report artifact upload

Open the latest successful **Android APK Build** workflow run and download the `ramazan-flow-debug-*` artifact.

## Product roadmap

Android-native adaptation notes and prioritized development ideas are documented in [`ANDROID_PRODUCT_ROADMAP.md`](ANDROID_PRODUCT_ROADMAP.md).

## Security and product scope

- No API keys are required for public market data.
- No authenticated exchange endpoints are called.
- No order execution is implemented.
- Raw trades remain in bounded memory; Room stores only one-second aggregates.
- Exchange access can still be affected by IP/region policy even though native Android has no browser CORS restriction.

This software is market-data visualization, not investment advice.
