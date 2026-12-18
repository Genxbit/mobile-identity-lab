# Mobile Identity Lab

A hands-on mobile identity lab with Android Compose, SwiftUI and a Ktor backend. It explores email/password, passkeys, Google and Facebook sign-in, external OIDC with OAuth 2.0 Authorization Code + PKCE, TOTP MFA, sessions and token refresh, and account recovery. Email delivery and age assurance are simulated. The lab is for learning, not production use.

**Quick links:** [Run Android](#android) · [Run iOS](#ios) · [Configure sign-in providers](#optional-sign-in-setup) · [Learn the flows](#learn-and-verify)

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
- iOS: SwiftUI, AuthenticationServices passkeys, Google Sign-In, Meta Login, AppAuth OIDC, Keychain sessions and refresh experiments.
- Server: Ktor email/password, WebAuthn passkeys, provider-token validation, OIDC token validation, sessions, MFA, and recovery.
- Email changes update the local account. Email delivery and age assurance are simulated. Provider sign-in and live passkey setup need your own configuration.
- Accounts and sessions are in memory and reset when the server restarts.

See the [authorization guide](docs/AUTHORIZATION_GUIDE.md) for short request/response examples and sequence diagrams.

## Run locally

The backend is shared by both apps; choose the matching Caddy configuration in the Android or iOS steps below. These steps assume macOS. Install [JDK 25](https://adoptium.net/temurin/releases/?version=25) and [Caddy](https://caddyserver.com/) (`brew install caddy` with Homebrew). For Android, also install [Android Studio](https://developer.android.com/studio), Android SDK Platform 37.2 and Platform-Tools. The app supports API 28+.

### Start the backend

At the repository root, start Ktor:

```sh
APP_ENV=development ./gradlew :server:run
```

Ktor listens on `127.0.0.1:8080`. Verify it in another terminal:

```sh
curl http://localhost:8080/health
```

Choose one Caddy configuration for the device you are testing; both serve HTTPS on port `8443` and forward traffic to Ktor. Keep the chosen proxy running while testing.

For an **Android emulator or physical phone**, or a **physical iPhone**, use the LAN configuration:

```sh
export MAC_LAN_IP="$(ipconfig getifaddr en0)"
caddy run --config docs/dev/Caddyfile
```

For an **iOS Simulator**, use the loopback configuration instead:

```sh
caddy run --config docs/dev/Caddyfile.simulator --adapter caddyfile
```

Do not run both configurations at the same time because they use the same port. On first run Caddy may ask for your Mac login password to trust its local development CA on the Mac.

### Android

Make the SDK and `adb` available in your terminal:

```sh
export ANDROID_HOME="$HOME/Library/Android/sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
export JAVA_HOME="$(/usr/libexec/java_home -v 25)"
export PATH="$JAVA_HOME/bin:$PATH"
adb devices
```

#### Trust the local certificate once

Connect an emulator or Pixel with USB debugging enabled. Confirm it appears in `adb devices`, then copy Caddy’s public root certificate:

```sh
adb push "$HOME/Library/Application Support/Caddy/pki/authorities/local/root.crt" /sdcard/Download/caddy-local-root.crt
```

On the device, install it from **Settings → Security & privacy → More security settings → Encryption & credentials → Install a certificate → CA certificate**. Android may require a screen lock. The debug app trusts this user-installed CA; never install a CA you do not trust.

#### Build and install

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

Under **Developer tools → Backend connection**, enter the HTTPS base URL and tap **Save URL**. Android remembers the saved URL across restarts and uses it in preference to the build default. Switching backends clears the previous session.

If the app reports the backend unavailable, check that Ktor and Caddy are running, the phone and Mac are on the same Wi-Fi, the active URL uses the Mac’s current IP, and the Caddy certificate is installed on the device.

To test authenticator MFA with local Ktor, sign in with a verified test account and open **Explore → Protect an account**. Android requests a pending key automatically.

- On the same phone, tap **Copy setup key**. In a trusted authenticator, add a time-based account named Mobile Identity Lab and paste the key. Use a test-only authenticator profile with cloud sync off. The key passes through the system clipboard.
- From the emulator, select **Show QR code for another device** and scan it with a phone. Android uses ZXing locally to encode the server’s setup URI. The authenticator can generate codes offline.

Keep the setup key and QR code private. Enter the current six-digit code and tap **Confirm setup** within three minutes. **Get a new setup key** invalidates the previous pending key. To test sign-in, sign out, wait for a fresh code, then sign in again with email and password and enter that code. Keep both clocks synchronized. Restarting the in-memory server removes the test account and enrollment.

### iOS

The SwiftUI app targets iOS 17+. Open `ios/MobileIdentityLab.xcodeproj` in Xcode. The iOS app has Home, Explore and Session tabs; its source is grouped by app setup, presentation, domain, data and resources under `ios/MobileIdentityLab/`.

#### iOS Simulator

Use the shared Ktor backend above and start the **iOS Simulator** Caddy configuration in another terminal.

Trust the local Caddy root certificate once per simulator:

```sh
xcrun simctl keychain booted add-root-cert "$HOME/Library/Application Support/Caddy/pki/authorities/local/root.crt"
```

Open the Xcode project, select an iPhone Simulator and press **⌘R**. In the app, use **Developer tools → Check connection**. The simulator backend URL is `https://localhost:8443`.

#### Physical iPhone

The iPhone and Mac must be on the same Wi-Fi. `localhost` on the phone means the phone itself, so configure the app with your Mac’s LAN address. Start the shared backend and **LAN** Caddy configuration above. If `MAC_LAN_IP` was not set in that terminal, run:

```sh
export MAC_LAN_IP="$(ipconfig getifaddr en0)"
echo "iPhone backend URL: https://${MAC_LAN_IP}:8443"
```

Install and trust Caddy’s root certificate on the iPhone once:

1. In Finder, choose **Go → Go to Folder…** and open `~/Library/Application Support/Caddy/pki/authorities/local/`.
2. AirDrop `root.crt` to your iPhone and accept it.
3. Open **Settings** and install the downloaded profile. If **Profile Downloaded** does not appear, look under **General → VPN & Device Management**.
4. Go to **General → About → Certificate Trust Settings** and enable full trust for **Caddy Local Authority**.

This makes the iPhone trust certificates issued by your Mac’s local Caddy CA. Apple requires enabling full trust separately for manually installed root certificates; see [Apple’s instructions](https://support.apple.com/en-us/102390). In the app, open **Developer tools → Configure backend**, enter the printed `https://<MAC_LAN_IP>:8443` URL and tap **Check connection**. For `ERR_CERT_AUTHORITY_INVALID`, check certificate installation and full trust. For a timeout, check the IP, Wi-Fi and that Caddy is running.

To run on your iPhone, add your Apple account in Xcode, connect the phone and create the ignored file `ios/Signing.local.xcconfig` with your own team ID:

```xcconfig
DEVELOPMENT_TEAM = YOUR_TEAM_ID
```

`ios/Signing.xcconfig` includes this local file. Select the phone as the Xcode run destination and press **⌘R**. The project’s default bundle identifier is `dev.mobileidentitylab.ios`.

#### iOS session and account experiments

- **Token storage:** while signed in, choose memory or device-only Keychain under Session → Session experiments. The choice applies to the next session. Quitting discards in-memory credentials. Signing out clears both stores for this backend.
- **Refresh:** manual is the default. Reactive refresh retries one protected-profile request after HTTP 401. Proactive refresh is best-effort while the app is open; it pauses in background and checks session status when the app returns.
- **MFA:** open **Explore → Protect an account** with a verified test account. Setup starts automatically. Tap **Copy setup key** and paste it into a time-based entry in a trusted authenticator on the same iPhone. The pasteboard item stays local to the device and expires after one minute. From Simulator, use **Show QR code for another device** and scan it with a phone. Keep both private and use a test-only authenticator with cloud sync off. Confirm with the six-digit code within three minutes. **Get a new setup key** replaces the pending key. When an account requires MFA, sign-in pauses for the code before issuing a session.
- **Recovery and email change:** local development codes appear in the app. Recovery changes the test password and revokes sessions. These codes do not prove mailbox access.
- **Development controls:** expire/revoke/reset are disabled unless Ktor has both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true`. Restart Ktor after updating so `/health` reports `labControlsEnabled`. The apps treat a missing flag as disabled. Keep these controls on a trusted local network and use disposable accounts.

### Optional sign-in setup

Email/password works without provider accounts. The provider setup below covers Android and iOS. Google, Facebook, OIDC, and live passkeys need your own provider/domain configuration; their buttons stay unavailable until configured. Keep client settings in local ignored files and never commit secrets. The Facebook app secret belongs only in the server environment. No provider accounts or external resources are created by this project.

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

iOS — in `ios/Signing.local.xcconfig`, set the iOS client ID, web/server client ID and reversed iOS client ID from the same Google project:

```xcconfig
GOOGLE_IOS_CLIENT_ID = YOUR_IOS_CLIENT_ID.apps.googleusercontent.com
GOOGLE_SERVER_CLIENT_ID = YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com
GOOGLE_REVERSED_CLIENT_ID = com.googleusercontent.apps.YOUR_IOS_CLIENT_ID
```

The reversed ID is the iOS OAuth client ID with its dot-separated parts reversed. The iOS app checks that they match before enabling Google. Add the iOS bundle ID `dev.mobileidentitylab.ios` in the Google iOS OAuth client. The SDK uses the registered reversed ID URL scheme; Ktor validates the token audience against the web client ID.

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

iOS — add the Meta app ID and client token to `ios/Signing.local.xcconfig`:

```xcconfig
FACEBOOK_APP_ID = YOUR_FACEBOOK_APP_ID
FACEBOOK_CLIENT_TOKEN = YOUR_FACEBOOK_CLIENT_TOKEN
```

Add the iOS bundle ID `dev.mobileidentitylab.ios` as an iOS platform in the Meta app and keep it in development mode for testing. The app requests only `public_profile`. It accepts a Meta access token; Limited Login may return an authentication token, which the current Ktor API does not support and the app reports without fallback. Do not put the Meta app secret in the client.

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

iOS — add issuer and public native client settings to `ios/Signing.local.xcconfig` and register the exact redirect URI at the issuer:

```xcconfig
OIDC_ISSUER = https://YOUR_AUTHORIZATION_SERVER
OIDC_CLIENT_ID = YOUR_NATIVE_APP_CLIENT_ID
OIDC_REDIRECT_URI = dev.mobileidentitylab.ios:/oauth2redirect
```

Configure the same iOS issuer and client ID for Ktor below. The iOS flow uses the system browser, PKCE S256, state and the API-issued nonce; Ktor remains a relying party and does not host authorization endpoints. Do not use a client secret in the app.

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

### Passkey sign-in (public domain required)

Passkeys need a public HTTPS domain for app association. The iOS app and Android app use the same RP domain; the API can remain local behind Caddy. You must control the public domain to test real passkeys.

#### Android

First complete the local setup above once. It creates the Android debug signing key; you will rebuild the app with the RP domain in step 2.

##### 1. Publish the domain association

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

##### 2. Configure Android

Build with `-PpasskeyRpId=<RP-domain>`, using the same domain as step 1. Until you replace the default `passkeys.example.test`, Android shows the domain requirement in Explore and disables Passkey in the sign-in chooser. Gradle sets the app's `asset_statements` manifest resource to reference `https://<RP-domain>/.well-known/assetlinks.json`. Append this property to the Android install command above and reinstall the app.

##### 3. Configure Ktor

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

##### 4. Register and use a passkey

After setup, create and verify an email test account, sign in, and register a passkey. Registration requires an authenticated account. A credential provider must accept the installed app build. Google Password Manager app/site sharing requires Play publication; other providers may differ. The domain and provider requirements also apply to emulators. See [Android passkey prerequisites](https://developer.android.com/identity/credential-manager/prerequisites).

#### iOS

1. **Publish the Apple association file.** On the same public HTTPS RP domain, host `/.well-known/apple-app-site-association` with no extension or redirect. Return JSON with the app’s Apple application identifier prefix and bundle ID:

   ```json
   {
     "webcredentials": {
       "apps": ["YOUR_APP_IDENTIFIER_PREFIX.dev.mobileidentitylab.ios"]
     }
   }
   ```

   Replace the sample identifier with the App ID used for signing. The file must be publicly reachable over HTTPS.

2. **Configure the app locally.** In the ignored `ios/Signing.local.xcconfig`, set your signing team and the RP domain (hostname only):

   ```xcconfig
   DEVELOPMENT_TEAM = YOUR_TEAM_ID
   PASSKEY_RP_ID = your-rp-domain.example
   ```

   The project adds the `webcredentials` Associated Domains entitlement using this RP ID. Rebuild and install the app with your team.

3. **Configure Ktor.** Set the same RP ID and its exact HTTPS origin. The iOS origin is the RP web origin, unlike Android’s APK-key hash:

   ```sh
   export WEBAUTHN_RP_ID='your-rp-domain.example'
   export WEBAUTHN_IOS_ORIGIN="https://${WEBAUTHN_RP_ID}"
   APP_ENV=development ./gradlew :server:run
   ```

   If testing Android too, also configure `WEBAUTHN_ANDROID_ORIGIN` as shown above.

4. **Try the journeys.** Verify an email test account, then open **Explore → Set up a passkey** and create one. Sign out, choose **Passkey** on Home, and continue to test discoverable sign-in. The iOS app uses AuthenticationServices; Ktor verifies the credential. The public association domain is separate from the local API URL. See [Apple’s passkey setup](https://developer.apple.com/documentation/authenticationservices/connecting-to-a-service-with-passkeys).

## Learn and verify

```sh
./gradlew :server:test :android:app:testDebugUnitTest :android:app:assembleDebug
```

- [Authorization flows](docs/AUTHORIZATION_GUIDE.md)
- [Project state and roadmap](docs/PROJECT_STATE.md) · [Architecture](docs/ARCHITECTURE.md) · [Feature matrix](docs/FEATURE_MATRIX.md)
- [API contract](docs/api/openapi.yaml) · [Security guidance](docs/SECURITY_GUIDANCE.md)

Run the iOS unit tests in Xcode with **⌘U**. To include the local Ktor journey on a booted iPhone 17 Simulator, run this from the repository root with Ktor and Caddy running:

```sh
TEST_RUNNER_LOCAL_KTOR=1 xcodebuild -project ios/MobileIdentityLab.xcodeproj \
  -scheme MobileIdentityLab -destination 'platform=iOS Simulator,name=iPhone 17' \
  -parallel-testing-enabled NO test
```

The live test uses a disposable account and a separate Keychain entry. The journey changes the login email and checks the new address. Code delivery is simulated. Age scenarios are user-selected and do not verify age. TOTP codes are verified by the local server.

Use only disposable test data. Never enable lab reset controls on an untrusted network or deployed server. See [AGENTS.md](AGENTS.md) for project rules.
