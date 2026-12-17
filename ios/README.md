# Identity Lab for iOS

The SwiftUI app targets iOS 17+. It has Home, Explore and Session tabs for email sign-in, protected profile, MFA, account recovery and session experiments. Real passkeys and federated sign-in are later phases.

## Find the code

Start at [IdentityRoot](MobileIdentityLab/App/IdentityRoot.swift) for app setup and navigation. [Presentation](MobileIdentityLab/Presentation) groups screens by feature and contains the shared view model. [Domain](MobileIdentityLab/Domain) holds models and session rules. [Data](MobileIdentityLab/Data) contains networking, token storage and [one file per repository](MobileIdentityLab/Data/Repositories). Artwork and strings live in [Resources](MobileIdentityLab/Resources).

## Run on Simulator

Use Xcode with an iPhone simulator, JDK 25 and Caddy. Run commands from the repository root. Skip services already running. The Android Caddy setup also serves localhost.

1. Start Ktor with simulated email delivery.

   ```sh
   APP_ENV=development ./gradlew :server:run
   ```

2. Start the loopback HTTPS proxy in another terminal.

   ```sh
   caddy run --config docs/dev/Caddyfile.simulator --adapter caddyfile
   ```

3. Open Simulator. Once per simulator, trust your Mac’s Caddy public root. This simulator will trust certificates issued by that CA.

   ```sh
   xcrun simctl keychain booted add-root-cert "$HOME/Library/Application Support/Caddy/pki/authorities/local/root.crt"
   ```

4. Open [MobileIdentityLab.xcodeproj](MobileIdentityLab.xcodeproj), select the iPhone and press ⌘R. Tap the gear and **Check connection**. The default is `https://localhost:8443`.

## Try the journey

Choose **Sign in with email**. Use a fresh address such as `demo@example.test` and a disposable password of 15–128 characters. Tap **Create test account**, enter the displayed code and verify. No email is sent. Open the protected profile, refresh, relaunch to check restoration, then sign out and sign in again.

A pending registration can resume on the same backend while the session and code are valid. Codes expire after ten minutes or five failed attempts. Use a fresh address after expiry. Ktor loses accounts and sessions on restart. Each HTTPS backend has its own Keychain entry. Signing out clears the local session first. If server revocation cannot be confirmed, the app warns you that the remote session may still be active.

## Tests

⌘U runs the offline tests. To include the local Ktor journey on a booted iPhone 17, run the following with both services running. Change the destination name if needed.

```sh
TEST_RUNNER_LOCAL_KTOR=1 xcodebuild -project ios/MobileIdentityLab.xcodeproj \
  -scheme MobileIdentityLab -destination 'platform=iOS Simulator,name=iPhone 17' \
  -parallel-testing-enabled NO test
```

Set `TEST_RUNNER_LOCAL_KTOR=1` to include `localJourney()` against the running local backend. The live test uses a disposable account and a separate Keychain entry. Email/recovery delivery and email change are simulated; no email is sent. Age scenarios are user-selected and do not verify age. TOTP codes are verified by the local server.

## Session and account experiments

- **Token storage:** while signed in, choose memory or device-only Keychain under Session → Session experiments. The choice applies to the next session. Quitting discards in-memory credentials. Signing out clears both stores for this backend.
- **Refresh:** manual is the default. Reactive refresh retries one protected-profile request after HTTP 401. Proactive refresh is best-effort while the app is open. It pauses in background and checks session status when the app returns.
- **MFA:** while signed in, start authenticator setup, add the displayed one-time URI to an authenticator app, then confirm with its current six-digit code. The URI contains the shared secret; keep it private. When an account requires MFA, sign-in pauses for the code before issuing a session.
- **Recovery and email change:** local development codes appear in the app. Recovery changes the test password and revokes sessions. These codes do not prove mailbox access.
- **Development controls:** expire/revoke/reset are disabled unless the Ktor process has both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true`. Keep these controls on a trusted local network and use disposable accounts.
