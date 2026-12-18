# Architecture

## Android

```mermaid
flowchart LR
  Host["AppNavHost and typed feature graphs"] --> Screens["Feature screens"]
  Screens --> FeatureVM["Feature ViewModels"]
  Screens --> IdentityVM["Shared IdentityViewModel"]
  FeatureVM --> UseCases["Focused use cases"]
  FeatureVM --> Repos["Repositories"]
  IdentityVM --> UseCases
  IdentityVM --> Repos
  IdentityVM --> Timer["ProactiveSessionRefresh"]
  Timer --> Repos
  UseCases --> Repos
  UseCases --> Session["SessionManager"]
  Repos --> Session
  Session --> IdentityVM
  Session --> Storage["TokenStorage"]
  Repos --> Network["Runtime API provider, Retrofit and OkHttp"]
  Network --> Ktor["Ktor API"]
```

### Presentation and navigation

The single `android/app` module groups screens, state, ViewModels, and graph entries under `presentation/feature`. Shared stateless controls live in `presentation/components`, and the theme lives in `presentation/theme`. Screens use the shared scaffold and Material 3 controls. Stateless content takes state and named callbacks so previews can run with sample values and no Hilt.

`AppNavHost` owns the navigation controller. Feature graph extensions register serializable destinations, read route arguments with `toRoute()`, and pass screens navigation callbacks. `AppNavigator` checks the current entry and uses single-top navigation. Home is the start destination, and tab switches save and restore state. The auth graph handles method selection and sign-in, including email or MFA verification when required. On success it is removed inclusively and the app opens the Signed In destination.

Screens resolve their own ViewModels and collect state with `collectAsStateWithLifecycle()`. Destination scope is the default for flows such as sign-in, recovery, email, MFA, and profile. Activity scope keeps shared identity state, Developer Tools results across panels, and passkey registration feedback across sign-out. Loading state uses typed operations. Error dialogs use nullable `UiText` with a shared fallback and feature-specific messages. User cancellation is silent, and passwords stay local to the form until submission and pass through unchanged.

### Repositories and session state

The five repositories cover authentication, session, account, profile, and developer tools. Authentication covers all sign-in methods. Repositories construct request DTOs and reuse response DTOs when they fit the caller. Retrofit endpoints are grouped by API family and share the runtime API provider and OkHttp client. Hilt provides these dependencies and the platform adapters. Use cases coordinate steps such as provider or passkey sign-in, email verification, MFA challenge completion, password recovery, and backend switching.

`IdentityViewModel` observes the token-free `SessionSnapshot` and exposes shared identity state and feedback. `SessionRepository` owns restoration, refresh, sign-out, and local credential clearing. The shared session lock also coordinates backend and lab session changes. `SwitchBackendUseCase` validates the candidate before clearing the old session and activating the new backend. Backend switching and lab reset invalidate prior Developer Tools and passkey results. Protected profile results are scoped to the current session and backend generation.

`ProactiveSessionRefresh` owns the timer in the Activity ViewModel's coroutine scope. It observes the strategy and monotonic expiry deadline, replaces the timer when either changes, and passes the expected deadline to the repository so a superseded timer cannot refresh a newer session. `LoadProtectedProfileUseCase` handles reactive refresh with one retry after a protected-profile HTTP 401. Definitive refresh rejection clears local credentials. Transient transport and server failures retain them.

`SessionManager` publishes session state and delegates credential storage to `TokenStorage`. Storage choices are memory, plain Preferences DataStore, and DataStore encrypted with AES-GCM using an Android Keystore key. The choice applies to the next sign-in. An active session keeps its current mode. Android saves the HTTPS origin with the token pair and discards saved credentials on restore if the origin is missing or differs from the active backend. Backup rules exclude the token DataStore file from cloud backup and device transfer. Keystore encryption protects persisted bytes at rest.

### Native credentials

Google uses Credential Manager to obtain an ID token, Facebook uses the Meta SDK to obtain an access token, and OIDC uses AppAuth for the system-browser flow. Google and OIDC carry a Ktor-issued nonce. Passkey registration and authentication use a Credential Manager adapter that receives the foreground Activity for the request. Missing provider configuration makes the provider action unavailable. Timber logs sanitized action names only. See the [authorization guide](AUTHORIZATION_GUIDE.md) for the exchanges with Ktor.

## iOS

### Presentation and navigation

The [SwiftUI app](../README.md#ios) targets iOS 17 and later. `IdentityRoot` owns the shared `@MainActor @Observable` model and the Home, Explore, and Session `TabView`. The tabs own their navigation stacks. Home presents Developer Tools, and the root presents the protected profile sheet. Views live in feature folders under `Presentation`, with reusable views and modifiers in `Presentation/Components`. Local form and presentation state use `@State`, while bindings expose values a view edits. Screen previews use sample values or the offline preview model.

The shared model coordinates async actions and session transitions. Its typed `Action` values drive loading feedback, and an optional error message drives alerts. Native navigation and controls, semantic assets, SF Symbols, and String Catalogs are the presentation defaults. See the [iOS guidelines](../AGENTS.md#ios-development-guidelines) for when to introduce a separate feature model and what to verify on a simulator.

### Repositories and session state

Repositories for authentication, session, profile, account, MFA, and developer tools share `IdentityClient` and its HTTPS `URLSession` transport. They call explicit endpoints with `Codable` models from the [OpenAPI contract](api/openapi.yaml). `IdentityRoot` constructs the backend-scoped client and token store when the app composes the model. Simple operations call repositories directly. Focused use cases handle passkeys, federated sign-in, and session policy.

`SessionUseCase` restores and refreshes the session and applies returned grants. Email verification uses a restricted session, while pending MFA carries a challenge and no tokens. The token store holds the pair together, in memory or in a single device-only Keychain item scoped to the HTTPS backend. Keychain is the default. Sign-out clears local credentials before requesting server revocation, with a warning if revocation cannot be confirmed.

The shared model owns the proactive timer and starts or cancels it in response to scene activity, session state, and refresh strategy. Reactive refresh retries one protected-profile request after a 401. When the backend changes, the app deactivates the old client and recreates the root and model for the new URL. The client checks that it is still active after requests so old responses cannot update the new context.

### Native credentials

The AuthenticationServices adapter converts WebAuthn options into native passkey requests. The authentication repository returns the credential response to Ktor for verification. iOS uses the `webcredentials` Associated Domains entitlement and a public AASA file. GoogleSignIn, Meta Login, and AppAuth sit behind the federated sign-in adapter, with settings supplied by the local Xcode configuration. Ktor verifies the credentials and decides whether MFA is required. See the [authorization guide](AUTHORIZATION_GUIDE.md) and [passkey setup](../README.md#passkey-sign-in-public-domain-required).

## Backend

Ktor exposes `GET /health` and the platform-neutral `/api/v1` routes in [OpenAPI](api/openapi.yaml). Email registration/login, verification, session refresh/rotation, logout, recovery, TOTP MFA, and protected profile use `EmailIdentityService` with an `InMemoryEmailIdentityService` implementation. It hashes passwords with Argon2id and stores only opaque token hashes in its in-memory session state. Email and recovery message delivery is simulated; development codes are returned in-app. Recovery updates the local password hash and revokes sessions. TOTP generation/verification uses `otp-java` (RFC 6238); enrollment secrets, one-use challenges and replay state remain in memory. All session issuance paths share the MFA gate and do not return tokens until the challenge succeeds. Passkeys use a separate `PasskeyService` backed by Yubico's WebAuthn library. `FederatedIdentityService` verifies Google and external OIDC JWTs with Nimbus against trusted issuers, audiences, expiry and one-use nonce; OIDC discovery/JWKS URLs and all provider requests require HTTPS, redirects are rejected, and provider responses are size-limited. Facebook tokens are checked with Meta's token debug endpoint and app identity. Missing server configuration fails closed. Google/OIDC require a provider-verified email; Facebook uses the verified provider subject without requesting or exposing an email address. Existing email accounts are never auto-linked. Account/session and public credential data, plus short-lived single-use ceremonies/nonces, live in memory and disappear when the process restarts. Accounts use stable UUIDs. A unique normalized email index supports password login and recovery. Confirming a change replaces the index entry and invalidates outstanding changes and stale recovery codes. Session, passkey, MFA and provider references keep the same account ID. Age assurance is also simulated: the user-selected scenario is acknowledged by the API but is not verified, treated as age evidence, or used to change access. A real integration is blocked on provider selection and review of its data and consent requirements.

The health response includes a single `labControlsEnabled` flag. Clients treat a missing flag as disabled. Session expiration, revocation and reset routes return 404 unless both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true` are explicitly provided to the local server process. The default local startup enables only development email codes: `APP_ENV=development ./gradlew :server:run`. Add `LAB_CONTROLS_ENABLED=true` only on a trusted private network with disposable accounts; these routes are reachable over the LAN HTTPS proxy and can reset state. Never enable them in a deployed environment or on an untrusted network.

## Passkeys and WebAuthn

Yubico `webauthn-server-core` creates and verifies registration and discoverable authentication ceremonies. Credential Manager consumes the library's WebAuthn JSON directly and returns a response JSON that is passed back to the verifier. Registration requires an authenticated, verified email account; the account's random 32-byte user handle is independent of its email. The service requires user verification, discoverable credentials, exact configured RP ID and app origin, challenge expiry and single use, library signature validation, account binding, and signature-counter checks (including authenticators whose counters remain zero). Only the credential public key, ID, user handle and counter are stored. No private key is sent to or stored by the server.

Configure `WEBAUTHN_RP_ID` to a stable domain and `WEBAUTHN_ANDROID_ORIGIN` to `android:apk-key-hash:<Base64URL SHA-256 signing-certificate hash>`. Digital Asset Links must associate that domain with the app package and certificate over publicly trusted HTTPS. The public association host can differ from the LAN API host served by Caddy. Server tests use a test-only synthetic P-256 authenticator that produces real signatures for Yubico's verifier; no test-only verifier or production fallback is used. Attestation trust is not evaluated; the library validates the ceremony and credential key but the lab does not identify or certify authenticator hardware. Keep the service in-memory and local-only; see the [README passkey setup](../README.md#passkey-sign-in-public-domain-required).

## OAuth/OIDC boundary

The lab backend does not implement OAuth or OIDC authorization endpoints. Android and iOS use AppAuth for the external issuer's authorization-code flow: discovery, system browser, PKCE, state, nonce and token exchange. On iOS, AppAuth's external user-agent session resumes from the registered custom URL scheme. The in-progress flow is transient; after process death the user may need to start sign-in again. The Ktor API acts only as a relying-party/resource API: it validates the resulting ID token and issues the lab session. It must not become a custom authorization server. The client and server require operator-provisioned issuer/client configuration and a registered redirect URI; without it, sign-in fails clearly and never falls back to simulation.

## Development network

Ktor listens on `127.0.0.1:8080`; Caddy terminates local HTTPS on port 8443 and proxies to Ktor. Android requests require HTTPS and cleartext is disabled. The debug app accepts user-installed certificate authorities through Android's debug-only trust override, while certificate and hostname validation stay enabled. See [README setup](../README.md) and the example [Caddyfile](dev/Caddyfile). Production release builds trust system certificates only.
