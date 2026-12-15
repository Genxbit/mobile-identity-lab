# Mobile Identity Lab

A hands-on lab for learning modern native mobile identity and CIAM. Phase 1 provides a native Android Compose app, a minimal Ktor health endpoint, and an `ios/` directory reserved for later work. Authentication is intentionally not implemented yet.

## Phase 1 layout

- `android/app/` — Kotlin and Jetpack Compose identity screen.
- `server/` — Kotlin/Ktor server with `GET /health` returning `{"status":"ok"}`.
- `ios/` — reserved for the future Swift, UIKit, and Swift Concurrency client.
- `docs/` — project state, architecture, and the backend OpenAPI contract.

The app's backend-connection check uses plain HTTP for local development. The endpoint carries no credentials or user data. Do not reuse this development network configuration for authentication or production traffic.

## Android structure

The Android UI is identity-focused: Compose `IdentityScreen` → `IdentityViewModel` (`StateFlow`) → `CheckBackendConnectionUseCase` → the single `IdentityRepository`. The repository uses a Retrofit service, backed by a shared OkHttp client, to call the health endpoint as a basic backend-connection check. Hilt provides Retrofit and OkHttp and binds the repository implementation. Future identity operations can extend this repository and API service without creating a health-specific repository. Timber is planted only in debug builds; logs report connection outcomes and errors without logging request or response bodies.

## Prerequisites

- JDK 21
- Android SDK platform 37.2 and platform tools
- Android Studio or a physical Android device for installing the app

On macOS, if the SDK tools are not already on your path:

```sh
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
```

## Run the server

From the repository root:

```sh
./gradlew :server:run
```

The server listens on port 8080. Verify it from another terminal:

```sh
curl http://localhost:8080/health
```

Expected response: `{"status":"ok"}`.

## Run on an Android emulator

The default API base URL is `http://10.0.2.2:8080`, which reaches the host machine from the standard Android emulator. With the server running, build and install:

```sh
./gradlew :android:app:installDebug
```

Open **Mobile Identity Lab** and tap **Check backend connection**.

## Run on a physical Android device over Wi-Fi (recommended)

Connect the phone with USB debugging enabled and accept its debugging prompt. Put the phone and development machine on the same Wi-Fi network. Start the server:

```sh
./gradlew :server:run
```

In another terminal, build and install using the development machine's current Wi-Fi IP. On macOS, get it from the active Wi-Fi interface (commonly `en0`) and pass it to Gradle:

```sh
API_HOST=$(ipconfig getifaddr en0)
./gradlew :android:app:installDebug "-PapiBaseUrl=http://${API_HOST}:8080"
```

Open **Mobile Identity Lab** and tap **Check backend connection**. The app talks directly to the server over Wi-Fi, so `adb reverse` is not needed. If the device cannot connect, check that macOS Firewall allows incoming connections and that the Wi-Fi network permits devices to reach each other. The IP can change when the network changes; rebuild with the current address. On Linux or Windows, find the machine's Wi-Fi IPv4 address with the operating system's network tools and pass it in the same `-PapiBaseUrl` format.

## Development principles

See [AGENTS.md](AGENTS.md) for the project goals and development guidelines. Keep implementations incremental and understandable, use established platform and security APIs, document simulated behavior and important decisions, and never commit secrets or log credentials.
