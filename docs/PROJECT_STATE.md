# Project state

## Current checkpoint

**Phases 2–13 are implemented for their documented scope.** Phase 9 adds only a simulated age-assurance scenario; no provider is selected and no age decision is made. Android and iOS clients support local email/session flows, native passkeys, Google Sign-In, Facebook Login and external OIDC authorization-code flow with PKCE, plus account recovery and server-enforced TOTP MFA. Provider apps and OIDC issuer still need operator-supplied configuration; none were registered or provisioned for this project, and live provider login remains unverified. iOS Facebook Limited Login tokens are not accepted by the current Ktor contract. A live passkey ceremony also remains unverified because the required public app/domain association and compatible credential provider are not configured. Accounts, MFA secrets, sessions and credentials disappear on server restart. Email delivery/change remain simulated. See the [roadmap](ROADMAP.md) and [feature matrix](FEATURE_MATRIX.md).

## Phase 2 delivered

- Android Compose identity interface with backend URL configuration, authentication methods, session and account controls, feature status, and a sanitized event log.
- Retrofit endpoints grouped by API family and five Android repository contracts for authentication, session, account, profile, and developer tools. Multi-step authentication flows use focused use cases.
- Hilt dependency injection, OkHttp networking, Timber logging, StateFlow UI state, focused Google/Facebook credential-provider interfaces, passkey/session/token-storage interfaces, and an AppAuth OIDC browser flow.
- Ktor endpoint coverage for email/password, provider sign-in, sessions and refresh, MFA, recovery, email changes/verification, simulated age-assurance scenario, protected profile, and development controls. Phase 6 replaced the simulated passkey endpoints with the WebAuthn service.
- OpenAPI contract, architecture notes, feature matrix, and implementation roadmap.
- Backend contract tests and Android repository/use-case unit tests.
- Physical Pixel LAN workflow verified: the app reached the development backend and displayed `Available (HTTP 200)`. The current machine IP is intentionally not recorded here.

## Security and simulation notes

- Implemented email registration/login and session endpoints return `simulated: false`. Passwords are Argon2id-hashed, and access/refresh tokens are opaque random values stored as hashes on the server. Account/session persistence, rate limiting, and real email delivery are out of scope.
- Email verification is a ten-minute, one-time local account-state transition with a five-attempt limit. The development code is returned to the same app session, so it does not prove mailbox access; no email is sent.
- Password recovery uses expiring one-time local codes, generic responses and bounded attempts. Development code delivery is shown in-app; successful recovery updates the Argon2id hash and revokes existing sessions. There is no email delivery or persistent storage.
- Authenticator MFA uses an RFC 6238 library, requires an authenticated account for enrollment, gates every session issuance path, and issues no tokens until challenge verification. Challenge expiry, attempt limits and TOTP time-step replay rejection are covered. Secrets are volatile in-memory; authenticator loss requires local lab reset.
- Passkey ceremonies are verified with Yubico's WebAuthn server library; automated tests cover signatures, challenge, origin/RP binding, expiry, replay, and account binding. Attestation trust is not evaluated, and live device/provider validation remains pending.
- Google and Facebook use native provider SDKs; Ktor validates the ID/access tokens against provider configuration. Provider app setup is operator-owned and no email-based auto-linking occurs.
- Android supports in-memory tokens, intentionally unencrypted DataStore, and AES-GCM encrypted DataStore using Android Keystore. Storage selection applies on next sign-in. Keystore protects stored bytes at rest but does not protect secrets from a compromised/running app. Never use personal passwords or credentials.
- Refresh can be manual, reactive after a protected-profile HTTP 401 (one retry), or proactive while the app process is alive. Invalid refresh clears local credentials; transient failures preserve them. Server sessions remain in memory, so a backend restart invalidates restored client tokens.
- OIDC uses AppAuth with an external issuer and the system browser; Ktor validates ID tokens as a relying-party/resource API and is not an authorization server.
- Development-only backend controls require both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true`.

## Phase 3 delivered

**Demo-oriented Android UI.** The interface has Home, Explore, and Session destinations; guided sign-in and demo verification; protected profile reveal; and dedicated Explore flows for passkeys, MFA, recovery, email, and Age Signals. Session experiments are grouped under the active session. Developer tools are limited to backend connection, feature status, event log, and demo reset. Screen copy is in Android resources, colors use the shared Material theme, and screen content has Compose previews. Phase 3 did not add real authentication or change backend contracts. See the [implementation roadmap](ROADMAP.md).

See the [design reference](design/phase-3-android/README.md).

## Phase 4 delivered

**Ktor-managed local email identity.** This choice keeps the learning flow visible in the existing Ktor service and avoids introducing a CIAM service or an external provider SDK in this phase. The server is a local training implementation, not a production CIAM replacement. Android API traffic requires HTTPS through Caddy for local device testing. Durable server storage and real email delivery remain later work; Android credential storage and refresh experiments are implemented in Phase 5.

## Phase 6 device-test requirements

Native Credential Manager testing on a Pixel and an emulator has the same RP-domain requirements: a stable public HTTPS domain must serve `/.well-known/assetlinks.json` directly, containing the app package and signing-certificate fingerprint. The app manifest and Ktor server must use that RP ID, and the server Android origin must match the installed build's signing certificate. A local IP, `.local` host, Caddy CA, or emulator does not replace the public association. The RP domain is separate from the API URL; use the Mac LAN address through Caddy on a Pixel and `https://10.0.2.2:8443` on an emulator.

Credential-provider acceptance is a separate requirement. Google's credential-sharing guide says Google Password Manager requires the app to be published on Google Play for app/site credential sharing; a locally sideloaded debug APK may therefore be rejected. Other Credential Manager providers may have different rules. See the [README testing notes](../README.md#native-passkey-testing).

## Phase 7 delivered

Google Sign-In obtains a provider ID token with Credential Manager; Facebook Login obtains an access token with Meta's Android SDK. AppAuth performs OIDC discovery, browser authorization, PKCE, state and token exchange. Ktor verifies Google/OIDC signatures and claims through Nimbus and checks Meta tokens against the configured app. Provider subject records map to in-memory lab accounts only when email is verified, and local accounts are never auto-linked by email. See the [provider setup guide](../README.md#optional-provider-setup).

## Phase 10 delivered

The [SwiftUI client setup and journey](../README.md#ios) covers local HTTPS, email registration, interrupted verification, sign-in, protected profile, Keychain restoration, rotating refresh and logout. Pending MFA keeps the profile locked. Eight Swift Testing checks passed on iPhone 17 Simulator with iOS 26.5, including the local Ktor journey. Home was inspected in light and dark appearance with Dynamic Type. Physical iPhone and VoiceOver checks remain pending.

## Phase 11 delivered

The iOS client now has native Home, Explore and Session tabs. Explore includes TOTP setup, password recovery, simulated email change and age scenarios. Home handles MFA challenges. Developer tools show backend feature status and sanitized activity. Session includes in-memory or Keychain storage, manual/reactive/proactive refresh, rotation choice, clear-local versus server logout and capability-gated development controls. Provider and passkey actions remain deferred. The simulator build and all 15 iOS tests passed on iPhone 17 Simulator with local Ktor, including recovery, refresh rotation, a protected-profile request and logout. Physical-device, VoiceOver and authenticator enrollment checks remain pending.

## Phase 12 delivered

The iOS client supports native passkey registration for verified signed-in accounts and discoverable passkey sign-in through AuthenticationServices. Ktor verifies the resulting WebAuthn responses and accepts a separately configured exact iOS RP web origin alongside the Android origin. iOS option/response mapping and server origin acceptance/rejection tests are in place. The entitlement and local RP-domain configuration are included. Public AASA hosting and a live iPhone ceremony remain unverified; no domain file was published or external resource provisioned.

**Phase 13 delivered:** iOS Google Sign-In obtains a nonce-bound ID token, Facebook Login exchanges an access token, and AppAuth performs external OIDC Authorization Code + PKCE with state and nonce. Provider configuration is read from the ignored `ios/Signing.local.xcconfig`; missing values disable the choices. Facebook Limited Login is reported as unsupported because Ktor accepts access tokens only. Automated client checks cover nonce ordering, typed token exchange and rejection of simulated nonces. Provider/issuer setup and live validation remain pending; no external resources were provisioned.

## Related documents

- [Architecture](ARCHITECTURE.md)
- [Roadmap](ROADMAP.md)
- [Feature matrix](FEATURE_MATRIX.md)
- [API contract](api/openapi.yaml)
- [Setup and test guide](../README.md)
