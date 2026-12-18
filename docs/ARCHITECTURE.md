# Architecture

## Android

```mermaid
flowchart LR
  UI[Home, Explore, Session and developer tools] --> VM[IdentityViewModel / StateFlow]
  UI --> SignInVM[SignInViewModel]
  UI --> ProfileVM[ProfileViewModel]
  UI --> RecoveryVM[RecoveryViewModel]
  UI --> SessionVM[SessionViewModel]
  UI --> ToolsVM[DeveloperToolsViewModel]
  UI --> PasskeyVM[PasskeySetupViewModel]
  UI --> MfaVM[MfaViewModel]
  UI --> EmailVM[EmailManagementViewModel]
  MfaVM --> Mfa[Enrollment confirmation and challenge verification]
  MfaVM --> AccountRepo
  Mfa --> AccountRepo
  Mfa --> Session
  EmailVM --> Email[VerifyEmailUseCase]
  Email --> AuthRepo
  Email --> AccountRepo
  Email --> Session
  VM --> UC[Focused use cases for multi-step flows]
  SignInVM --> SignIn[SignInUseCase]
  SignIn --> Session
  RecoveryVM --> CompleteRecovery[CompleteAccountRecoveryUseCase]
  CompleteRecovery --> AccountRepo
  CompleteRecovery --> SessionRepo
  CompleteRecovery --> Session
  SignIn --> AuthRepo[AuthenticationRepository]
  VM --> SessionRepo[SessionRepository]
  RecoveryVM --> AccountRepo
  EmailVM --> AccountRepo[AccountRepository]
  ProfileVM --> LoadProfile[LoadProtectedProfileUseCase]
  LoadProfile --> ProfileRepo[ProfileRepository]
  VM --> DeveloperToolsRepo[DeveloperToolsRepository]
  ToolsVM --> DeveloperToolsRepo
  AuthRepo --> ApiProvider[Shared runtime API provider]
  SessionRepo --> ApiProvider
  AccountRepo --> ApiProvider
  ProfileRepo --> ApiProvider
  DeveloperToolsRepo --> ApiProvider
  ApiProvider --> Factory[Runtime Retrofit service factory]
  Factory --> Retrofit[Explicit API-family Retrofit interfaces]
  Retrofit --> OkHttp[Shared OkHttp]
  OkHttp --> Ktor[Ktor API]
  SignIn --> Google[GoogleCredentialProvider]
  Google --> CredentialMgr[Credential Manager + Google ID token]
  SignIn --> Facebook[FacebookCredentialProvider]
  Facebook --> MetaSDK[Facebook Login SDK]
  SignIn --> OIDC[AppAuth external browser flow]
  PasskeyVM --> Passkeys[Passkey use cases]
  SignIn --> Passkeys
  Passkeys --> CM[Android Credential Manager]
  Passkeys --> AuthRepo
  VM --> Session[SessionManager interface]
  Session --> Storage[TokenStorage interface]
  SessionVM --> Storage
  Storage --> DataStore[Preferences DataStore]
  Storage --> KeyStore[Android Keystore AES-GCM]
```

Android uses five domain repository contracts grouped by responsibility: authentication, session, account, profile, and developer tools. Authentication includes all supported sign-in methods, so adding a provider does not require adding a provider-specific repository. Each contract has its own implementation, while Retrofit methods are grouped into API-family interfaces for authentication, passkeys, providers, sessions, accounts, profile, and backend tools. A singleton API provider shares the configured service set across those repository implementations, so runtime backend URL changes apply consistently. Every Retrofit method declares its endpoint and wire request/response types. Android repositories construct REST requests and reuse response models when they fit the caller. SessionManager stores credentials and publishes a token-free session snapshot. Use cases coordinate multi-step flows such as passkey registration/authentication and Google/Facebook sign-in; simple operations use the relevant repository directly. Hilt provides the network client, repositories, provider credential adapters, session manager, and token-storage adapter. Timber is used for sanitized event names only. Android presentation is organized into feature packages under presentation/feature. Each feature owns its navigation entries, screens and any feature-specific state or components. AppNavHost in presentation/navigation wires the graphs together. Shared stateless controls live in presentation/components, and the theme lives in presentation/theme. The typed NavHost starts at Home and owns the back stack, including the Explore and Session tabs and the developer panels. Tab switches save and restore state. The auth graph contains method selection and sign-in verification. When the session becomes authenticated, navigation removes the auth graph inclusively and opens the dedicated Signed In destination. Developer panels receive a typed panel argument through the navigation graph. Navigation entries pass named callbacks to screens. Feature screens resolve their own ViewModels, collect state, and render their own loading and errors. Sign-in, recovery, session preferences, MFA, email management, and Age Assurance use destination-scoped Hilt ViewModels. The selected authentication method travels in the typed sign-in route. The shared identity ViewModel stays Activity-scoped for session and backend state, and developer tools retain their latest health and feature-status results across panels. The host registers destinations and owns the back stack. Screen content accepts state and named event handlers and supports previews with sample data. SignInViewModel owns sign-in form state and calls SignInUseCase for credential validation, provider sign-in, and session establishment. RecoveryViewModel calls the account repository to request a code and CompleteAccountRecoveryUseCase to complete recovery and reconcile the active session. AgeAssuranceViewModel persists the selected scenario and runs the simulated request through the account repository. PasskeySetupViewModel owns registration and keeps its result available after logout so the learner can try passkey sign-in. Switching backends or resetting the lab invalidates that result. MfaViewModel owns authenticator setup and challenge UI. EmailManagementViewModel owns verification and simulated email change UI. Their use cases publish successful registration verification and MFA challenge completion through the shared session manager. The session repository owns restoration, refresh, sign-out, and local credential clearing. The shared session lock also coordinates lab session changes and backend switching. The backend switch use case validates the new configuration before clearing the old session. Developer tools discard results from the previous lab generation. IdentityViewModel observes session state and owns shared screen feedback. ProfileViewModel loads and scopes protected profile data to the active session and backend. Refresh and the protected-profile retry run in use cases. SessionViewModel owns the tab’s token-storage preference, and DeveloperToolsViewModel owns backend health checks and feature status. Password fields stay local to the UI until submit, and passwords are passed through as entered.

Google Sign-In obtains a provider-issued ID token through Credential Manager; Facebook Login obtains an access token through Meta's SDK. Both tokens are sent only to explicit typed Retrofit methods. Missing app configuration disables the provider action, and there is no stub fallback. OIDC uses AppAuth to discover an external issuer, launch the system browser, generate state and PKCE values, exchange the authorization code, and return the ID token for server verification. The server-issued nonce is carried through the OIDC and Google flows. Provider SDK results are never logged. Passkey registration and sign-in use a dedicated Credential Manager adapter, with the foreground Activity passed only for the duration of a request. Cancellation or provider failure is not redirected to a stub. Android token storage can be selected as in-memory, intentionally unencrypted Preferences DataStore, or DataStore encrypted with AES-GCM using an Android Keystore key. The choice applies to the next sign-in; an active session keeps its current storage mode. Tokens are restored after the backend URL is configured, then checked with the server and refreshed if the access token is no longer active. Reactive refresh is limited to one retry after a protected-profile HTTP 401. Proactive refresh runs in the app ViewModel scope and uses a monotonic expiry deadline derived from the server-reported lifetime. A change to the session deadline replaces the old timer. Definitive refresh rejection clears the local credentials, while transient transport/server errors keep them. The manifest disables backup, and Android 11 and Android 12+ rules explicitly exclude the token DataStore file from cloud backup and device transfer. Keystore encryption protects persisted bytes at rest, not tokens in a compromised or running app. MFA-pending sign-in responses carry a short-lived challenge ID but no tokens; the MFA use case sends the challenge and code through the account repository, and the session manager stores credentials only after successful verification.

## iOS

The [SwiftUI client setup](../README.md#ios) targets iOS 17+ and presents Home, Explore and Session tabs. Views render state and send events to a `@MainActor @Observable` view model. Typed authentication, session, profile, account, MFA and development repositories call explicit `URLSession` endpoints using `Codable` models from the [OpenAPI contract](api/openapi.yaml). Construct these dependencies at app startup and pass them through initializers; no DI framework or separate framework modules are needed. A shared token-store protocol supports in-memory and Keychain implementations; Keychain entries are scoped to the HTTPS backend and use device-only accessibility. Refresh behavior is configurable as manual, reactive with one profile retry, or proactive while the app is active. Event logging records fixed action labels only. Recovery/email-delivery and age-assurance responses remain clearly simulated, while TOTP is verified by Ktor.

Add repositories as authentication, session, account, profile and developer tools need them. Call repositories directly for simple requests. Use focused use cases to coordinate multiple operations or apply business rules. Use Swift concurrency, `URLSession` and typed `Codable` models matching [OpenAPI](api/openapi.yaml). Share models when the API and UI need the same data. Keep credentials out of view state and log only sanitized event names with `Logger`.

Keep session state in one place. Distinguish pending email verification (a restricted session) from pending MFA (no tokens). Store token pairs in Keychain by default, with an in-memory option in Phase 11. Bind credentials to the configured backend. On a backend change, discard old in-flight results and prevent credentials from crossing hosts. Serialize refresh and replace rotated tokens together.

The app recreates the view model and repositories when the backend changes. Keychain stores the token pair in a single device-only item per HTTPS origin. Refresh runs during restoration or on demand. Native passkeys use AuthenticationServices. Phase 13 provider adapters use GoogleSignIn, Meta Login and AppAuth; configuration comes from the ignored local Xcode xcconfig, and absent settings disable the corresponding action. Ktor verifies credentials and decides whether MFA is required. See the [roadmap](ROADMAP.md) for origin and token compatibility checks.

Phase 12 adds an `AuthenticationServices` adapter behind the authentication repository/use-case path. It converts the existing Yubico WebAuthn options into native registration/assertion requests and sends the resulting WebAuthn response JSON back to Ktor. Ktor accepts the configured iOS RP web origin independently from Android's APK-key origin; both use the same RP ID and Yubico verification. iOS app association uses the `webcredentials` Associated Domains entitlement and a public AASA file. Keep the RP domain configurable in local signing settings; the API may remain on local HTTPS.

## Backend

Ktor exposes `GET /health` and the platform-neutral `/api/v1` routes in [OpenAPI](api/openapi.yaml). Email registration/login, verification, session refresh/rotation, logout, recovery, TOTP MFA, and protected profile use `EmailIdentityService` with an `InMemoryEmailIdentityService` implementation. It hashes passwords with Argon2id and stores only opaque token hashes in its in-memory session state. Email and recovery message delivery is simulated; development codes are returned in-app. Recovery updates the local password hash and revokes sessions. TOTP generation/verification uses `otp-java` (RFC 6238); enrollment secrets, one-use challenges and replay state remain in memory. All session issuance paths share the MFA gate and do not return tokens until the challenge succeeds. Passkeys use a separate `PasskeyService` backed by Yubico's WebAuthn library. `FederatedIdentityService` verifies Google and external OIDC JWTs with Nimbus against trusted issuers, audiences, expiry and one-use nonce; OIDC discovery/JWKS URLs and all provider requests require HTTPS, redirects are rejected, and provider responses are size-limited. Facebook tokens are checked with Meta's token debug endpoint and app identity. Missing server configuration fails closed. Google/OIDC require a provider-verified email; Facebook uses the verified provider subject without requesting or exposing an email address. Existing email accounts are never auto-linked. Account/session and public credential data, plus short-lived single-use ceremonies/nonces, live in memory and disappear when the process restarts. Email change remains simulated. Age assurance is also simulated: the user-selected scenario is acknowledged by the API but is not verified, treated as age evidence, or used to change access. A real integration is blocked on provider selection and review of its data and consent requirements.

Session expiration, revocation, reset, and capability routes return 404 unless both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true` are explicitly provided to the local server process. The default local startup enables only development email codes: `APP_ENV=development ./gradlew :server:run`. Add `LAB_CONTROLS_ENABLED=true` only on a trusted private network with disposable accounts; these routes are reachable over the LAN HTTPS proxy and can reset state. Never enable them in a deployed environment or on an untrusted network.

## Passkeys and WebAuthn

Yubico `webauthn-server-core` creates and verifies registration and discoverable authentication ceremonies. Credential Manager consumes the library's WebAuthn JSON directly and returns a response JSON that is passed back to the verifier. Registration requires an authenticated, verified email account; the account's random 32-byte user handle is independent of its email. The service requires user verification, discoverable credentials, exact configured RP ID and app origin, challenge expiry and single use, library signature validation, account binding, and signature-counter checks (including authenticators whose counters remain zero). Only the credential public key, ID, user handle and counter are stored. No private key is sent to or stored by the server.

Configure `WEBAUTHN_RP_ID` to a stable domain and `WEBAUTHN_ANDROID_ORIGIN` to `android:apk-key-hash:<Base64URL SHA-256 signing-certificate hash>`. Digital Asset Links must associate that domain with the app package and certificate over publicly trusted HTTPS. The public association host can differ from the LAN API host served by Caddy. Server tests use a test-only synthetic P-256 authenticator that produces real signatures for Yubico's verifier; no test-only verifier or production fallback is used. Attestation trust is not evaluated; the library validates the ceremony and credential key but the lab does not identify or certify authenticator hardware. Keep the service in-memory and local-only; see the [README passkey setup](../README.md#passkeys-on-a-physical-pixel).

## OAuth/OIDC boundary

The lab backend does not implement OAuth or OIDC authorization endpoints. Android and iOS use AppAuth for the external issuer's authorization-code flow: discovery, system browser, PKCE, state, nonce and token exchange. On iOS, AppAuth's external user-agent session resumes from the registered custom URL scheme. The in-progress flow is transient; after process death the user may need to start sign-in again. The Ktor API acts only as a relying-party/resource API: it validates the resulting ID token and issues the lab session. It must not become a custom authorization server. The client and server require operator-provisioned issuer/client configuration and a registered redirect URI; without it, sign-in fails clearly and never falls back to simulation.

## Development network

Ktor listens on `127.0.0.1:8080`; Caddy terminates local HTTPS on port 8443 and proxies to Ktor. Android requests require HTTPS and cleartext is disabled. The debug app accepts user-installed certificate authorities through Android's debug-only trust override, while certificate and hostname validation stay enabled. See [README setup](../README.md) and the example [Caddyfile](dev/Caddyfile). Production release builds trust system certificates only.
