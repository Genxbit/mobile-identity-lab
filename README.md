# Mobile Identity Lab

A hands-on native mobile identity and CIAM learning lab. The Android Compose app uses a small Ktor-managed email identity flow for registration, email verification, login, sessions, refresh/rotation, logout and a protected profile. Accounts and sessions exist only in server memory and reset on restart. Other identity methods remain deterministic simulations. Use only disposable test accounts; this is a learning service, not a production identity system.

## Repository

- `android/app/` — Kotlin, Compose, Hilt, Coroutines/StateFlow, Retrofit/OkHttp, Timber, and a responsibility-based identity repository/use-case path.
- `server/` — Kotlin/Ktor API with in-memory email accounts/session state and explicit stubs for later identity phases.
- `docs/` — architecture, roadmap, implementation matrix and OpenAPI 3.1 contract.
- `ios/` — reserved for the future Swift/UIKit implementation.

## Requirements

- A JDK supported by Gradle 9; Gradle daemon toolchain is configured to Java 25.
- Android SDK platform 37.2 and platform tools.
- Android Studio or an Android device for installing the app.
- Caddy for local HTTPS on a physical Android device (`brew install caddy` on macOS).

On macOS, if the SDK tools are not on your path:

```sh
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
```

## Start the server

Start the Ktor API. It listens on `127.0.0.1:8080`, ready for the local Caddy HTTPS proxy:

```sh
APP_ENV=development ./gradlew :server:run
```

Check the health endpoint locally over HTTP (this local server-to-proxy hop carries no app credentials):

```sh
curl http://localhost:8080/health
```

Expected response: `{"status":"ok"}`. `APP_ENV=development` exposes the local verification code. Add `LAB_CONTROLS_ENABLED=true` only when you need the lab reset/expire/revoke tools; those controls can delete accounts or sessions and are reachable to devices on the trusted LAN. Use disposable test data and disable them when finished. Never enable them on a deployed service or an untrusted network.

## Local HTTPS with Caddy

Caddy provides free local HTTPS using its own local certificate authority. This is for development and testing; public deployments should use a publicly trusted certificate. Reserve the development Mac's Wi-Fi IP in the router so the address stays stable. In another terminal, install Caddy and start the checked-in reverse-proxy config:

```sh
brew install caddy
export MAC_LAN_IP="$(ipconfig getifaddr en0)"
caddy run --config docs/dev/Caddyfile
```

The proxy serves HTTPS on port 8443 and forwards to Ktor on loopback port 8080. The debug Android app trusts user-installed certificate authorities for all HTTPS hosts, while retaining normal certificate and hostname checks. Install only a trusted development CA, keep the app in debug, and remove the user CA after testing. To trust Caddy on the Pixel or emulator, copy its public root certificate to the device and install it as a CA certificate:

```sh
adb push "$HOME/Library/Application Support/Caddy/pki/authorities/local/root.crt" /sdcard/Download/caddy-local-root.crt
```

On the Pixel, open **Settings → Security & privacy → More security settings → Encryption & credentials → Install a certificate → CA certificate**, and choose the downloaded file. Android may require setting a screen lock first. The root certificate and Caddy private data stay on your machine; do not add them to the repository. The app trusts user CAs only in debug builds and still validates that the certificate matches the URL's IP address.

## Run on Android

For an emulator, the Caddy config includes the emulator host alias `10.0.2.2`; the default URL is `https://10.0.2.2:8443`. For a physical Pixel, set the Mac's Wi-Fi address as the hostname used by both Caddy and Android. Build and install:

```sh
export MAC_LAN_IP="$(ipconfig getifaddr en0)"
./gradlew :android:app:installDebug "-PapiBaseUrl=https://${MAC_LAN_IP}:8443"
```

No `adb reverse` is needed. Open **Mobile Identity Lab** and use a disposable email plus a password of at least 15 characters. Registration creates a pending local account; use the Email verification Explore flow and its development-only code. This code is returned to the same app session, so it demonstrates an account-state transition and does not prove mailbox access. Login and protected profile access require the transition to complete. The server stores only an Argon2id password hash, but all account/session data is in memory and is lost when the process restarts.

### Try the complete skeleton

Lab reset, forced expiry, revocation, and capability routes are disabled by default. To use them, stop the server and restart it with `APP_ENV=development LAB_CONTROLS_ENABLED=true ./gradlew :server:run`. Keep this enabled only on a trusted private network with disposable accounts; any device that can reach the Mac's port 8443 can use these development controls.

Try the passkey registration and authentication options to see the WebAuthn-shaped contract and simulated assertion. Google/Facebook actions show how the platform stub feeds the backend contract; the provider never validates a real account. OIDC reports that an external authorization server is not configured.

Enroll MFA, create a challenge, and verify with the displayed demo code `123456`. Try recovery, email verification/change, and the Age Signals account stub. Select **Expire session** or **Revoke session**, then observe protected-profile and refresh behavior. **Reset lab** clears the in-memory server account/session state. The server process must remain running during these exercises.

### Explore Android session handling

In the signed-in **Session** screen, choose a token storage mode. The selection applies to the **next sign-in**, so sign out and sign in again to compare in-memory, unencrypted DataStore, and Keystore-encrypted DataStore. The encrypted option uses AES-GCM with a non-exportable key in Android Keystore. App backup is disabled, and the token DataStore file is explicitly excluded from cloud backup and device-to-device transfer. This is a learning comparison: Keystore protects stored bytes at rest, not a compromised/running app. In-memory tokens disappear when the app process ends; DataStore choices restore credentials after process recreation if the local backend session still exists.

Choose Manual, Reactive, or Proactive refresh in session experiments. Reactive refresh occurs only after the protected profile returns HTTP 401 and retries that request once. Proactive refresh uses the expiry returned by the server and runs only while the app process remains alive. Force expiry/revocation to see invalid refresh clear local credentials. A network or server error preserves them so the learner can retry. The backend keeps session state in memory, so restarting it invalidates credentials persisted by the Android app.

## Verify the project

```sh
./gradlew :server:test :android:app:testDebugUnitTest :android:app:assembleDebug
```

On a connected Pixel, run the Android Keystore/DataStore instrumentation checks:

```sh
./gradlew :android:app:connectedDebugAndroidTest
```

## Lab boundaries

- Email/password uses Argon2id password hashes and opaque in-memory sessions, but has no durable database, rate limiting, production email delivery, or deployment hardening. The verification code is returned only while `APP_ENV=development` is set.
- Passkey options resemble WebAuthn DTOs, but no authenticator, attestation, origin, or signature verification runs.
- Google and Facebook results are simulated and provider tokens are not validated.
- OAuth/OIDC with PKCE must use a real external authorization server and a native OIDC client in a later phase. This backend is not an authorization server.
- Android offers in-memory, unencrypted DataStore, and Keystore-encrypted DataStore modes. These are training implementations; persisted bearer tokens are still sensitive and must be kept private.
- Android API calls require HTTPS. Cleartext traffic is disabled; the debug app accepts user-installed CAs for the local Caddy setup. Other provider, passkey, recovery, MFA, and age assurance flows remain simulated.

See [architecture](docs/ARCHITECTURE.md), [roadmap](docs/ROADMAP.md), [feature matrix](docs/FEATURE_MATRIX.md), and [API contract](docs/api/openapi.yaml). Follow [AGENTS.md](AGENTS.md) when extending the lab.
