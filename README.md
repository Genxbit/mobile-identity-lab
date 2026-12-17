# Mobile Identity Lab

A hands-on mobile identity lab with an Android Compose client and Ktor backend. It explores email/password, passkeys, Google and Facebook sign-in, external OIDC with OAuth 2.0 Authorization Code + PKCE, TOTP MFA, sessions and token refresh, and account recovery. Email delivery and age assurance are simulated. The lab is for learning, not production use. The [SwiftUI app](ios/README.md) supports email sign-in, a protected profile and Keychain sessions. [Run it on Simulator](ios/README.md#run-on-simulator).

## The demo UI

Design references, not screenshots of the running app:

<table>
  <tr><th>Sign-in journey</th><th>Explore and session</th></tr>
  <tr>
    <td><img src="docs/design/phase-3-android/mockups/sign-in-journey.png" width="420" alt="Sign-in journey mockup"></td>
    <td><img src="docs/design/phase-3-android/mockups/explore-journeys.png" width="420" alt="Explore and identity journeys mockup"></td>
  </tr>
</table>

More screens and artwork are in the [design reference](docs/design/phase-3-android/README.md).

## What’s implemented

- Android: Kotlin, Jetpack Compose, Credential Manager, Google and Facebook SDKs, AppAuth, and token-storage experiments.
- Server: Ktor email/password, WebAuthn passkeys, provider-token validation, OIDC token validation, sessions, MFA, and recovery.
- Email delivery, email changes, and age assurance are simulated. Provider sign-in and live passkey setup need your own configuration.
- Accounts and sessions are in memory and reset when the server restarts.

See the [authorization guide](docs/AUTHORIZATION_GUIDE.md) for short request/response examples and sequence diagrams.

## Try it locally

These commands assume macOS. Install [Android Studio](https://developer.android.com/studio), [JDK 25](https://adoptium.net/temurin/releases/?version=25), and [Caddy](https://caddyserver.com/). In Android Studio’s SDK Manager, install Android SDK Platform 37.2 and Android SDK Platform-Tools. The app supports API 28+.

Make the SDK and `adb` available in your terminal:

```sh
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
export JAVA_HOME="$(/usr/libexec/java_home -v 25)"
export PATH="$JAVA_HOME/bin:$PATH"
adb devices
```

### 1. Start Ktor

In a terminal at the repository root:

```sh
APP_ENV=development ./gradlew :server:run
```

Ktor listens on `127.0.0.1:8080`. In another terminal, confirm it is ready:

```sh
curl http://localhost:8080/health
```

### 2. Start local HTTPS

This is required because the Android app rejects cleartext API traffic. Keep Caddy running while using the app:

```sh
brew install caddy # first time only
export MAC_LAN_IP="$(ipconfig getifaddr en0)"
caddy run --config docs/dev/Caddyfile
```

Caddy serves HTTPS on port `8443` and forwards to Ktor. It uses a local development certificate authority.

### 3. Trust the local certificate once

Connect an emulator or Pixel with USB debugging enabled. Confirm it appears in `adb devices`, then copy Caddy’s public root certificate:

```sh
adb push "$HOME/Library/Application Support/Caddy/pki/authorities/local/root.crt" /sdcard/Download/caddy-local-root.crt
```

On the device, install it from **Settings → Security & privacy → More security settings → Encryption & credentials → Install a certificate → CA certificate**. Android may require a screen lock. The debug app trusts this user-installed CA; never install a CA you do not trust.

### 4. Build and install

For an **emulator** (default URL is `https://10.0.2.2:8443`):

```sh
./gradlew :android:app:installDebug
```

For a **Pixel on the same Wi-Fi** as the Mac:

```sh
export MAC_LAN_IP="$(ipconfig getifaddr en0)"
./gradlew :android:app:installDebug "-PapiBaseUrl=https://${MAC_LAN_IP}:8443"
```

Open the app and create a disposable test account. Use a password with at least 15 characters, then complete the in-app email verification using the development code. No `adb reverse` is needed. Keep this setup on a trusted local network; do not use personal credentials.

If the app reports the backend unavailable, check that Ktor and Caddy are running, the phone and Mac are on the same Wi-Fi, the build uses the Mac’s current IP, and the Caddy certificate is installed on the device.

To try MFA, open **Explore → Protect your account** and scan the setup QR code with an authenticator app. Recovery and email verification codes are shown only in this local development flow; no email is sent.

## Optional sign-in setup

Email/password works without provider accounts. Google, Facebook, OIDC, and live passkeys each need external setup; their buttons stay unavailable until configured. Keep all values local and never commit secrets. The Facebook app secret belongs only in the server environment.

<details>
<summary>Google, Facebook, and OIDC configuration</summary>

Set up only the provider you want to test. No provider apps are registered by this project.

### Google Sign-In

Create Android and Web OAuth clients in one Google project. The Android OAuth client identifies this app using its package name and signing certificate. A debug build uses a local certificate, so build/install the app once, then run:

```sh
keytool -list -v -keystore "$HOME/.android/debug.keystore" -alias androiddebugkey -storepass android -keypass android
```

Copy the `SHA1` value from the output into the Android OAuth client in Google Cloud. Credential Manager and Ktor use the **Web client ID**. Put that ID in `googleServerClientId` and `GOOGLE_OIDC_CLIENT_ID` below. Configure consent and test users. See [Google setup](https://developers.google.com/codelabs/sign-in-with-google-android) and the [Credential Manager guide](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation).

Android — add to `$HOME/.gradle/gradle.properties`:

```properties
googleServerClientId=YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com
```

Ktor — set before starting the server:

```sh
export GOOGLE_OIDC_CLIENT_ID='YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com'
```

### Facebook Login

Create a Meta app with Facebook Login for Android. Set package `dev.mobileidentitylab` and activity `dev.mobileidentitylab.MainActivity`. Keep the app in development mode and add your account as a tester. The app secret stays on Ktor. [Meta Android setup](https://developers.facebook.com/docs/facebook-login/android/) · [Development roles](https://developers.facebook.com/docs/apps/managing-development-cycle).

Meta checks the Android signing key too. After building/installing the app once, run this command and copy its output into the Meta Android platform settings:

```sh
keytool -exportcert -alias androiddebugkey -keystore "$HOME/.android/debug.keystore" -storepass android | openssl sha1 -binary | openssl base64
```

Android — add to `$HOME/.gradle/gradle.properties`:

```properties
facebookAppId=YOUR_FACEBOOK_APP_ID
facebookClientToken=YOUR_FACEBOOK_CLIENT_TOKEN
```

Ktor — set before starting the server:

```sh
export FACEBOOK_APP_ID='YOUR_FACEBOOK_APP_ID'
export FACEBOOK_APP_SECRET='YOUR_FACEBOOK_APP_SECRET'
export FACEBOOK_GRAPH_API_VERSION='vYOUR_SUPPORTED_VERSION'
```

### External OIDC with PKCE

Register a public native client at an OIDC issuer that supports Authorization Code + PKCE. Register the exact redirect URI `dev.mobileidentitylab:/oauth2redirect`.

Android — add to `$HOME/.gradle/gradle.properties`:

```properties
oidcIssuer=https://YOUR_AUTHORIZATION_SERVER
oidcClientId=YOUR_NATIVE_APP_CLIENT_ID
oidcRedirectUri=dev.mobileidentitylab:/oauth2redirect
```

Ktor — set before starting the server:

```sh
export OIDC_ISSUER='https://YOUR_AUTHORIZATION_SERVER'
export OIDC_CLIENT_ID='YOUR_NATIVE_APP_CLIENT_ID'
```

After exporting values for the provider(s) you configured, restart Ktor:

```sh
APP_ENV=development ./gradlew :server:run
```

Sign-in fails closed when provider settings are missing; it never falls back to a simulation.

</details>

### Passkey sign-in (requires public domain setup)

Live passkey setup requires the same RP domain in the public domain association, Android app, and Ktor server. The API can remain local behind Caddy. If you do not control a public HTTPS domain, skip live passkey testing.

First complete the local setup above once. It creates the Android debug signing key; you will rebuild the app with the RP domain in step 2.

#### 1. Publish the domain association

Use a domain you control with public HTTPS. Host `https://<RP-domain>/.well-known/assetlinks.json` there. It must return HTTP 200 and `Content-Type: application/json` without a redirect. The file associates the domain with the Android package and signing certificate:

```json
[
  {
    "relation": ["delegate_permission/common.get_login_creds"],
    "target": {
      "namespace": "android_app",
      "package_name": "dev.mobileidentitylab",
      "sha256_cert_fingerprints": ["YOUR_DEBUG_CERT_SHA256_FINGERPRINT"]
    }
  }
]
```

The JSON must contain the installed app's colon-separated SHA-256 certificate fingerprint. Copy the value after `SHA256:` into `sha256_cert_fingerprints` above:

```sh
keytool -list -v -keystore "$HOME/.android/debug.keystore" -alias androiddebugkey -storepass android -keypass android
```

#### 2. Configure Android

Build with `-PpasskeyRpId=<RP-domain>`, using the same domain as step 1. Gradle sets the app's `asset_statements` manifest resource to reference `https://<RP-domain>/.well-known/assetlinks.json`. Append this property to the install command in step 4 and reinstall the app.

#### 3. Configure Ktor

Set `WEBAUTHN_RP_ID` to the same RP domain. Generate the Base64URL SHA-256 hash below and prefix its output with `android:apk-key-hash:` to form `WEBAUTHN_ANDROID_ORIGIN`. This server origin uses a different format than the colon-separated fingerprint in `assetlinks.json`.

Generate the server's Base64URL SHA-256 hash with:

```sh
keytool -exportcert -alias androiddebugkey -keystore "$HOME/.android/debug.keystore" -storepass android | openssl dgst -sha256 -binary | openssl base64 | tr '+/' '-_' | tr -d '='
```

Replace the sample values with your RP domain and command output, then start Ktor:

```sh
export WEBAUTHN_RP_ID='your-rp-domain.example'
export WEBAUTHN_ANDROID_ORIGIN='android:apk-key-hash:REPLACE_WITH_COMMAND_OUTPUT'
APP_ENV=development ./gradlew :server:run
```

#### 4. Register and use a passkey

After setup, create and verify an email test account, sign in, and register a passkey. Registration requires an authenticated account. A credential provider must accept the installed app build. Google Password Manager app/site sharing requires Play publication; other providers may differ. The domain and provider requirements also apply to emulators. See [Android passkey prerequisites](https://developer.android.com/identity/credential-manager/prerequisites).

## Learn and verify

```sh
./gradlew :server:test :android:app:testDebugUnitTest :android:app:assembleDebug
```

- [Authorization flows](docs/AUTHORIZATION_GUIDE.md)
- [Project state and roadmap](docs/PROJECT_STATE.md) · [Architecture](docs/ARCHITECTURE.md) · [Feature matrix](docs/FEATURE_MATRIX.md)
- [API contract](docs/api/openapi.yaml) · [Security guidance](docs/SECURITY_GUIDANCE.md)

Use only disposable test data. Never enable lab reset controls on an untrusted network or deployed server. See [AGENTS.md](AGENTS.md) for project rules.
