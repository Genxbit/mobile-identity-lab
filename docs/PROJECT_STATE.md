# Project state

## Current checkpoint

**Phase 2 — complete lab skeleton.** The Android Compose client and Ktor backend provide the full planned identity learning surface with deterministic simulated behavior. The debug app was installed and the backend health check succeeded on a physical Pixel over the local Wi-Fi network. No authentication or provider integration is real.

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

## Next phase

**Phase 3 — Demo-oriented Android UI.** Rework the current technical control screen into clear, guided identity journeys with approachable copy and visible outcomes. Keep protocol details available for learners in optional sections, and keep simulated status explicit. Phase 3 does not add real authentication or change backend contracts. See the [implementation roadmap](ROADMAP.md).

## Related documents

- [Architecture](ARCHITECTURE.md)
- [Roadmap](ROADMAP.md)
- [Feature matrix](FEATURE_MATRIX.md)
- [API contract](api/openapi.yaml)
- [Setup and test guide](../README.md)
