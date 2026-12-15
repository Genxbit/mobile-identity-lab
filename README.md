# Mobile Identity Lab

A hands-on native mobile identity and CIAM learning lab. The current Phase 2 skeleton provides an Android Compose identity lab and a Ktor API with deterministic in-memory stubs. **No authentication in this version is real.** Do not use real credentials or rely on simulated results for security decisions.

## Repository

- `android/app/` — Kotlin, Compose, Hilt, Coroutines/StateFlow, Retrofit/OkHttp, Timber, one identity repository and use-case path.
- `server/` — Kotlin/Ktor contract endpoints with a deterministic in-memory stub service.
- `docs/` — architecture, roadmap, implementation matrix and OpenAPI 3.1 contract.
- `ios/` — reserved for the future Swift/UIKit implementation.

## Requirements

- A JDK supported by Gradle 9; Gradle daemon toolchain is configured to Java 25.
- Android SDK platform 37.2 and platform tools.
- Android Studio or an Android device for installing the app.

On macOS, if the SDK tools are not on your path:

```sh
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
```

## Start the server

For the full local lab, explicitly enable development-only session reset, expiration, revocation, and capability routes:

```sh
APP_ENV=development LAB_CONTROLS_ENABLED=true ./gradlew :server:run
```

The server listens on port 8080 by default. Check it from another terminal:

```sh
curl http://localhost:8080/health
```

Expected response: `{"status":"ok"}`. Both the development environment and controls flag are required to expose lab controls; never set these for a deployed environment.

## Run on an Android emulator

The default app URL is `http://10.0.2.2:8080`. With the server running, build and install:

```sh
./gradlew :android:app:installDebug
```

Open **Mobile Identity Lab**, choose a method and try its actions. Test-only MFA and recovery flows use the displayed code `123456`.

## Run on a physical Pixel over Wi-Fi

Connect the device with USB debugging enabled and accept its prompt. Put the Pixel and development machine on the same Wi-Fi network. Start the server as above. In another terminal, pass the Mac's current Wi-Fi IPv4 address to Gradle (commonly interface `en0`):

```sh
API_HOST=$(ipconfig getifaddr en0)
./gradlew :android:app:installDebug "-PapiBaseUrl=http://${API_HOST}:8080"
```

No `adb reverse` is needed. If the device cannot connect, check the macOS firewall and Wi-Fi client isolation settings. Rebuild with the current address if the network assigns a new IP. On Linux or Windows, find the machine's Wi-Fi IPv4 address with the operating system's network tools and pass it in the same `-PapiBaseUrl` format.

### Try the complete skeleton

Use a made-up address such as `learner@example.test` and any throwaway password. Register with email/password, then request the protected profile. Try the passkey registration and authentication options to see the WebAuthn-shaped contract and simulated assertion. Google/Facebook actions show how the platform stub feeds the backend contract; the provider never validates a real account. OIDC reports that an external authorization server is not configured.

Enroll MFA, create a challenge, and verify with the displayed demo code `123456`. Try recovery, email verification/change, and the Age Signals account stub. Select **Expire session** or **Revoke session**, then observe protected-profile and refresh behavior. **Reset lab** clears the in-memory server account/session state. The server process must remain running during these exercises.

## Verify the project

```sh
./gradlew :server:test :android:app:testDebugUnitTest :android:app:assembleDebug
```

## Lab boundaries

- Email/password uses in-memory test account identifiers; the stub does not store or validate passwords.
- Passkey options resemble WebAuthn DTOs, but no authenticator, attestation, origin, or signature verification runs.
- Google and Facebook results are simulated and provider tokens are not validated.
- OAuth/OIDC with PKCE must use a real external authorization server and a native OIDC client in a later phase. This backend is not an authorization server.
- Token-storage choices other than in-memory are labeled stubs and do not persist tokens. Even in-memory tokens are fake lab values.
- HTTP and cleartext are for local development only; cleartext is enabled only in the debug Android manifest.

See [architecture](docs/ARCHITECTURE.md), [roadmap](docs/ROADMAP.md), [feature matrix](docs/FEATURE_MATRIX.md), and [API contract](docs/api/openapi.yaml). Follow [AGENTS.md](AGENTS.md) when extending the lab.
