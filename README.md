# Mobile Identity Lab

A hands-on native mobile identity and CIAM learning lab. The Android Compose app uses a small Ktor-managed email identity flow, Credential Manager passkeys, Google Sign-In, Facebook Login, and an external OIDC authorization-code flow with PKCE. The Ktor API validates provider credentials before creating local lab sessions. Accounts, sessions and passkey credentials exist only in server memory and reset on restart. Later account-protection flows remain deterministic simulations. Use only disposable test accounts; this is a learning service, not a production identity system.

## Repository

- `android/app/` — Kotlin, Compose, Hilt, Coroutines/StateFlow, Retrofit/OkHttp, Timber, and a responsibility-based identity repository/use-case path.
- `server/` — Kotlin/Ktor API with in-memory identity/session state, WebAuthn verification, and configured provider-token verification.
- `docs/` — architecture, roadmap, implementation matrix, [authorization flow guide](docs/AUTHORIZATION_GUIDE.md), and OpenAPI 3.1 contract.
- `ios/` — reserved for the future Swift/UIKit implementation.

## Requirements

- A JDK supported by Gradle 9; Gradle daemon toolchain is configured to Java 25.
- Android SDK platform 37.2 and platform tools. The Android app supports API 28 and later.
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

## Optional provider setup

Google, Facebook and OIDC need provider applications configured by you. No provider apps or external accounts are registered by this project. Leave these settings empty to keep the corresponding sign-in buttons unavailable. Values are local configuration; never commit them. The Google client ID, Facebook app ID/client token and OIDC client ID are public client identifiers. **Never put the Facebook app secret in Android or source control.**

Add client values to `$HOME/.gradle/gradle.properties` (outside the repository):

```properties
googleServerClientId=YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com
facebookAppId=YOUR_FACEBOOK_APP_ID
facebookClientToken=YOUR_FACEBOOK_CLIENT_TOKEN
oidcIssuer=https://YOUR_AUTHORIZATION_SERVER
oidcClientId=YOUR_NATIVE_APP_CLIENT_ID
oidcRedirectUri=dev.mobileidentitylab:/oauth2redirect
```

Set matching verifier configuration in the local server process:

```sh
export GOOGLE_OIDC_CLIENT_ID='YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com'
export FACEBOOK_APP_ID='YOUR_FACEBOOK_APP_ID'
export FACEBOOK_APP_SECRET='YOUR_FACEBOOK_APP_SECRET'
export FACEBOOK_GRAPH_API_VERSION='vYOUR_SUPPORTED_VERSION'
export OIDC_ISSUER='https://YOUR_AUTHORIZATION_SERVER'
export OIDC_CLIENT_ID='YOUR_NATIVE_APP_CLIENT_ID'
APP_ENV=development ./gradlew :server:run
```

Register the Android package/signing certificate with Google and Meta as their consoles require. The external OIDC client must be a public native client, allow Authorization Code with PKCE, and register exactly `dev.mobileidentitylab:/oauth2redirect` (or the value configured in Gradle). Use an external browser; the app does not collect the authorization server password. Google/Facebook tokens and OIDC ID tokens are sent only to the backend for verification, never written to logs. Existing local accounts are not automatically linked by email. Facebook Login requests only `public_profile`; the lab does not request or expose an email address for that provider.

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

### Native passkey testing

Phase 6 implementation is complete: the Android Credential Manager adapter and Ktor WebAuthn verification are implemented, and automated tests cover the server ceremony and Android request path. A live passkey create/sign-in ceremony has not been verified on the Pixel.

To try the native flow on either a Pixel or emulator, configure all of the following:

- A stable, publicly reachable HTTPS RP domain serving `/.well-known/assetlinks.json` directly with HTTP 200 and `Content-Type: application/json`. The file must associate `dev.mobileidentitylab` with the signing certificate used by the installed app.
- The same RP domain in the app build (`-PpasskeyRpId=...`) and Ktor (`WEBAUTHN_RP_ID`). Set `WEBAUTHN_ANDROID_ORIGIN` to `android:apk-key-hash:<Base64URL SHA-256 signing-certificate hash>` for that build.
- A Credential Manager provider that accepts the installed app. Google documents that Google Password Manager app/site credential sharing requires the app to be published on Google Play; a locally installed debug APK may not work with it. Other providers can have different requirements.

These association and provider requirements are the same on an emulator; an emulator does not bypass Digital Asset Links. Only the local API address differs: use the Mac's LAN URL through Caddy on a Pixel, or `https://10.0.2.2:8443` from an emulator. The API does not need to be public.

See the [Android passkey setup guide](https://developer.android.com/identity/passkeys/create-passkeys), [Credential Manager prerequisites](https://developer.android.com/identity/credential-manager/prerequisites), and Google's [credential-sharing requirements](https://codelabs.developers.google.com/seamless-credential-sharing).

### Try the complete skeleton

Lab reset, forced expiry, revocation, and capability routes are disabled by default. To use them, stop the server and restart it with `APP_ENV=development LAB_CONTROLS_ENABLED=true ./gradlew :server:run`. Keep this enabled only on a trusted private network with disposable accounts; any device that can reach the Mac's port 8443 can use these development controls.

Passkey creation and sign-in use Credential Manager and server-side WebAuthn verification when the Digital Asset Links and server origin are configured. Google/Facebook sign-in uses provider SDKs and server-side token verification when configured. OIDC uses AppAuth in the system browser and the server validates the returned ID token. These provider flows require the optional setup above; no simulated fallback is used. MFA and password recovery use local in-memory implementations; email change remains simulated. Age assurance only acknowledges a user-selected demo scenario and makes no age decision or access change; a provider must be selected before real integration.

To try MFA, sign in with a verified local test account, open **Explore → Protect your account**, and set up an authenticator app with the displayed provisioning URI or key. Confirm setup with the current authenticator code. Future sign-ins through any method require a fresh authenticator code before tokens are issued. TOTP secrets and account state are in memory and disappear at server restart. There are no authenticator recovery codes; reset the local lab if the authenticator is lost.

Account recovery displays a short-lived development code because no email is sent. A valid code is consumed when a permitted password reset succeeds; an invalid replacement password can be corrected without requesting another code. Recovery updates the local password and revokes its sessions; unknown accounts receive the same response and a decoy development code. Try email verification/change and the age assurance simulation for their remaining simulated behavior. Its selected scenario is an unverified demo input and does not affect access. Select **Expire session** or **Revoke session**, then observe protected-profile and refresh behavior. **Reset lab** clears the in-memory server account/session state. The server process must remain running during these exercises.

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
- Passkey registration and assertion verification use Yubico's WebAuthn server library and Android Credential Manager. Credential records, account state and ceremonies are in memory and disappear when Ktor restarts. This is a local learning service without durable storage, rate limiting, production deployment hardening or attestation trust evaluation. Passkey testing requires a public Digital Asset Links association and a compatible configured credential provider.
- Google and Facebook require developer-owned provider app configuration; the server validates returned credentials. The backend is not a custom OAuth/OIDC authorization server.
- OIDC uses the external issuer's browser-based authorization-code flow with PKCE. The issuer/client/redirect URI must be provisioned by the lab operator.
- Android offers in-memory, unencrypted DataStore, and Keystore-encrypted DataStore modes. These are training implementations; persisted bearer tokens are still sensitive and must be kept private.
- Android API calls require HTTPS. Cleartext traffic is disabled; the debug app accepts user-installed CAs for the local Caddy API setup. Account and TOTP state are volatile in-memory training data. Email delivery, email change, and age-assurance behavior remain simulated.

See [architecture](docs/ARCHITECTURE.md), [roadmap](docs/ROADMAP.md), [feature matrix](docs/FEATURE_MATRIX.md), and [API contract](docs/api/openapi.yaml). Follow [AGENTS.md](AGENTS.md) when extending the lab.
