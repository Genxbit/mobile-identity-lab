# Project state

## Current checkpoint

**Phases 2, 3, 4, and 5 are complete.** The Android Compose app and Ktor backend provide the demo-oriented identity learning surface. Phase 4 adds a deliberately small, Ktor-managed email identity flow with Argon2id password hashes, local-only email verification codes, short-lived access tokens, rotating refresh tokens, logout, and a protected profile. Phase 5 adds Android token storage comparisons and refresh lifecycle behavior. Accounts and sessions are in-memory and disappear on server restart. Provider, passkey, MFA, recovery, email change, and age-assurance flows remain simulated. See the [roadmap](ROADMAP.md) and [feature matrix](FEATURE_MATRIX.md).

## Phase 2 delivered

- Android Compose identity interface with backend URL configuration, authentication methods, session and account controls, feature status, and a sanitized event log.
- Retrofit endpoints grouped by API family and five Android repository contracts for authentication, session, account, profile, and developer tools. Multi-step authentication flows use focused use cases.
- Hilt dependency injection, OkHttp networking, Timber logging, StateFlow UI state, and replaceable platform-authentication, OIDC, session, and token-storage interfaces.
- Ktor endpoint coverage for email/password, WebAuthn-shaped passkey options and verification, provider sign-in, sessions and refresh, MFA, recovery, email changes/verification, Age Signals account linkage, protected profile, and development controls.
- OpenAPI contract, architecture notes, feature matrix, and implementation roadmap.
- Backend contract tests and Android repository/use-case unit tests.
- Physical Pixel LAN workflow verified: the app reached the development backend and displayed `Available (HTTP 200)`. The current machine IP is intentionally not recorded here.
- `ios/` remains reserved for its later roadmap phase.

## Security and simulation notes

- Implemented email registration/login and session endpoints return `simulated: false`. Passwords are Argon2id-hashed, and access/refresh tokens are opaque random values stored as hashes on the server. Account/session persistence, rate limiting, and real email delivery are out of scope.
- Email verification is a ten-minute, one-time local account-state transition. The development code is returned to the same app session, so it does not prove mailbox access; no email is sent.
- Passkey challenges are shaped for WebAuthn, but attestation, signatures, origin, and challenge binding are not verified.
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

## Next phase

**Phase 6 — Passkeys and Credential Manager.** Select the server WebAuthn library and RP/origin configuration, then replace the shaped stubs with a real Credential Manager and server verification flow.

## Related documents

- [Architecture](ARCHITECTURE.md)
- [Roadmap](ROADMAP.md)
- [Feature matrix](FEATURE_MATRIX.md)
- [API contract](api/openapi.yaml)
- [Setup and test guide](../README.md)
