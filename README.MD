# Smart Wallet

A demo Android application built with Kotlin, Jetpack Compose, and Clean Architecture. It has two flows:

- **Receipt Tracker** for recording purchase receipts on the device.
- **Peer-to-Peer (P2P) Payments** against a mock contact list and an in-process fake API. Nothing is sent over the network.

This is not a production wallet. There is no account login, card issuing, or crypto seed.

## Tech stack
- Jetpack Compose + Material 3
- Hilt
- Room
- Coroutines + Flow
- Clean Architecture (`data`, `domain`, `presentation`)
- Retrofit and OkHttp are on the classpath, but the app does not construct an HTTP client

## Setup
- JDK 17 or 21
- Android SDK Platform 36 and Build-Tools 34.0.0
- Gradle 8.6, provided by the wrapper
- Android Gradle Plugin 8.4.2, Kotlin 1.9.24, Compose compiler 1.5.14
- `minSdk` 26, `targetSdk` 34, `compileSdk` 36

```
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

There is no instrumented test source set. Unit tests cover money math, payment validation, receipt validation, and the Room repositories (Robolectric).

## Project structure
```
app/
  data/         Room, repositories, fake API
  domain/       Models, money math, use cases
  presentation/ Compose screens and view models
```
