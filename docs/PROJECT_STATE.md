# Project state

## Current checkpoint

**Phases 2 and 3 are complete; Phase 4 is next.** The Android Compose client and Ktor backend provide the planned identity learning surface with deterministic simulated behavior and a demo-oriented interface. The debug app was installed and the backend health check succeeded on a physical Pixel over the local Wi-Fi network. No authentication or provider integration is real.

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

- Responses carry `simulated: true`. Passwords are neither stored nor validated; sign-in accepts known test email identifiers.
- Passkey challenges are shaped for WebAuthn, but attestation, signatures, origin, and challenge binding are not verified.
- Google/Facebook credentials are simulated and never validated with provider SDKs.
- Tokens and demo codes are fake. Only the in-memory token selection retains a fake token pair during process life; DataStore and Keystore options are stubs.
- The backend is not an OAuth/OIDC authorization server. See [architecture](ARCHITECTURE.md) for the future external-server + PKCE boundary.
- Development-only backend controls require both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true`.

## Phase 3 delivered

**Demo-oriented Android UI.** The interface has Home, Explore, and Session destinations; guided sign-in and demo verification; protected profile reveal; and dedicated Explore flows for passkeys, MFA, recovery, email, and Age Signals. Session experiments are grouped under the active session. Developer tools are limited to backend connection, feature status, event log, and demo reset. Screen copy is in Android resources, colors use the shared Material theme, and screen content has Compose previews. Phase 3 did not add real authentication or change backend contracts. See the [implementation roadmap](ROADMAP.md).

See the [design reference](design/phase-3-android/README.md).

## Next phase

**Phase 4 — Email identity and session foundation.** First select and document the identity implementation approach. Then plan the real email registration/login, verification, session issuance, refresh/rotation, HTTPS, and security-test boundaries. Keep the simulated implementation clearly identified until each real flow replaces it.

## Related documents

- [Architecture](ARCHITECTURE.md)
- [Roadmap](ROADMAP.md)
- [Feature matrix](FEATURE_MATRIX.md)
- [API contract](api/openapi.yaml)
- [Setup and test guide](../README.md)
