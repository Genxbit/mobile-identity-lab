# Identity Lab for iOS

The SwiftUI app targets iOS 17+. Phase 10 covers email registration, local verification, sign-in, protected profile and Keychain sessions.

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

Xcode forwards `TEST_RUNNER_LOCAL_KTOR` to the test process as `LOCAL_KTOR`. Check the output for `localJourney() passed`. The live test uses a disposable account and a separate Keychain entry. [Phase 11](../docs/ROADMAP.md#phase-11--complete-the-ios-demo-journeys) adds MFA entry, Explore and Session experiments. For now, MFA accounts stay locked on iOS.
