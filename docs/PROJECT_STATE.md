# Project state

## Current checkpoint

**Phases 2–6 are complete.** The Android Compose app and Ktor backend provide the demo-oriented identity learning surface. Phase 4 adds a deliberately small, Ktor-managed email identity flow with Argon2id password hashes, local-only email verification codes, short-lived access tokens, rotating refresh tokens, logout, and a protected profile. Phase 5 adds Android token storage comparisons and refresh lifecycle behavior. Phase 6 adds Credential Manager passkey creation/discoverable sign-in and library-backed WebAuthn verification, with only public credential data in in-memory server state. Automated backend and Android tests pass. A live Credential Manager passkey ceremony was not verified on the Pixel; that provider-specific check needs a publicly hosted Digital Asset Links association and a credential provider that accepts the installed app. The same association/provider requirements apply to an emulator. Accounts, sessions and credentials disappear on server restart. Google/Facebook/OIDC, MFA, recovery, email change, and age-assurance flows remain simulated. See the [roadmap](ROADMAP.md) and [feature matrix](FEATURE_MATRIX.md).

## Phase 2 delivered

- Android Compose identity interface with backend URL configuration, authentication methods, session and account controls, feature status, and a sanitized event log.
- Retrofit endpoints grouped by API family and five Android repository contracts for authentication, session, account, profile, and developer tools. Multi-step authentication flows use focused use cases.
- Hilt dependency injection, OkHttp networking, Timber logging, StateFlow UI state, and replaceable platform-authentication, OIDC, session, and token-storage interfaces.
- Ktor endpoint coverage for email/password, provider sign-in, sessions and refresh, MFA, recovery, email changes/verification, Age Signals account linkage, protected profile, and development controls. Phase 6 replaced the simulated passkey endpoints with the WebAuthn service.
- OpenAPI contract, architecture notes, feature matrix, and implementation roadmap.
- Backend contract tests and Android repository/use-case unit tests.
- Physical Pixel LAN workflow verified: the app reached the development backend and displayed `Available (HTTP 200)`. The current machine IP is intentionally not recorded here.
- `ios/` remains reserved for its later roadmap phase.

## Security and simulation notes

- Implemented email registration/login and session endpoints return `simulated: false`. Passwords are Argon2id-hashed, and access/refresh tokens are opaque random values stored as hashes on the server. Account/session persistence, rate limiting, and real email delivery are out of scope.
- Email verification is a ten-minute, one-time local account-state transition. The development code is returned to the same app session, so it does not prove mailbox access; no email is sent.
- Passkey ceremonies are verified with Yubico's WebAuthn server library; automated tests cover signatures, challenge, origin/RP binding, expiry, replay, and account binding. Attestation trust is not evaluated, and live device/provider validation remains pending.
- Google/Facebook credentials are simulated and never validated with provider SDKs.
- Android supports in-memory tokens, intentionally unencrypted DataStore, and AES-GCM encrypted DataStore using Android Keystore. Storage selection applies on next sign-in. Keystore protects stored bytes at rest but does not protect secrets from a compromised/running app. Never use personal passwords or credentials.
- Refresh can be manual, reactive after a protected-profile HTTP 401 (one retry), or proactive while the app process is alive. Invalid refresh clears local credentials; transient failures preserve them. Server sessions remain in memory, so a backend restart invalidates restored client tokens.
- The backend is not an OAuth/OIDC authorization server. See [architecture](ARCHITECTURE.md) for the future external-server + PKCE boundary.
- Development-only backend controls require both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true`.

## Phase 3 delivered

**Demo-oriented Android UI.** The interface has Home, Explore, and Session destinations; guided sign-in and demo verification; protected profile reveal; and dedicated Explore flows for passkeys, MFA, recovery, email, and Age Signals. Session experiments are grouped under the active session. Developer tools are limited to backend connection, feature status, event log, and demo reset. Screen copy is in Android resources, colors use the shared Material theme, and screen content has Compose previews. Phase 3 did not add real authentication or change backend contracts. See the [implementation roadmap](ROADMAP.md).

See the [design reference](design/phase-3-android/README.md).

## Phase 4 delivered

**Ktor-managed local email identity.** This choice keeps the learning flow visible in the existing Ktor service and avoids introducing a CIAM service or an external provider SDK in this phase. The server is a local training implementation, not a production CIAM replacement. Android API traffic requires HTTPS through Caddy for local device testing. Durable server storage and real email delivery remain later work; Android credential storage and refresh experiments are implemented in Phase 5.

## Phase 6 device-test requirements

Native Credential Manager testing on a Pixel and an emulator has the same RP-domain requirements: a stable public HTTPS domain must serve `/.well-known/assetlinks.json` directly, containing the app package and signing-certificate fingerprint. The app manifest and Ktor server must use that RP ID, and the server Android origin must match the installed build's signing certificate. A local IP, `.local` host, Caddy CA, or emulator does not replace the public association. The RP domain is separate from the API URL; use the Mac LAN address through Caddy on a Pixel and `https://10.0.2.2:8443` on an emulator.

Credential-provider acceptance is a separate requirement. Google's credential-sharing guide says Google Password Manager requires the app to be published on Google Play for app/site credential sharing; a locally sideloaded debug APK may therefore be rejected. Other Credential Manager providers may have different rules. See the [README testing notes](../README.md#native-passkey-testing).

## Next phase

**Phase 7 — Federated sign-in and external OIDC/PKCE.**

## Related documents

- [Architecture](ARCHITECTURE.md)
- [Roadmap](ROADMAP.md)
- [Feature matrix](FEATURE_MATRIX.md)
- [API contract](api/openapi.yaml)
- [Setup and test guide](../README.md)
