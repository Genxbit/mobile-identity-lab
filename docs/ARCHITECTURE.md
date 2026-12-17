# Architecture

## Android

```mermaid
flowchart LR
  UI[Compose identity lab] --> VM[IdentityViewModel / StateFlow]
  VM --> UC[Focused use cases for multi-step flows]
  VM --> AuthRepo[AuthenticationRepository]
  VM --> SessionRepo[SessionRepository]
  VM --> AccountRepo[AccountRepository]
  VM --> ProfileRepo[ProfileRepository]
  VM --> DeveloperToolsRepo[DeveloperToolsRepository]
  UC --> AuthRepo
  AuthRepo --> ApiProvider[Shared runtime API provider]
  SessionRepo --> ApiProvider
  AccountRepo --> ApiProvider
  ProfileRepo --> ApiProvider
  DeveloperToolsRepo --> ApiProvider
  ApiProvider --> Factory[Runtime Retrofit service factory]
  Factory --> Retrofit[Explicit API-family Retrofit interfaces]
  Retrofit --> OkHttp[Shared OkHttp]
  OkHttp --> Ktor[Ktor API]
  VM --> Google[GoogleCredentialProvider]
  Google --> CredentialMgr[Credential Manager + Google ID token]
  VM --> Facebook[FacebookCredentialProvider]
  Facebook --> MetaSDK[Facebook Login SDK]
  VM --> OIDC[AppAuth external browser flow]
  VM --> Passkeys[Passkey use cases]
  Passkeys --> CM[Android Credential Manager]
  Passkeys --> AuthRepo
  VM --> Session[SessionManager interface]
  Session --> Storage[TokenStorage interface]
  Storage --> DataStore[Preferences DataStore]
  Storage --> KeyStore[Android Keystore AES-GCM]
```

Android uses five domain repository contracts grouped by responsibility: authentication, session, account, profile, and developer tools. Authentication includes all supported sign-in methods, so adding a provider does not require adding a provider-specific repository. Each contract has its own implementation, while Retrofit methods are grouped into API-family interfaces for authentication, passkeys, providers, sessions, accounts, profile, and backend tools. A singleton API provider shares the configured service set across those repository implementations, so runtime backend URL changes apply consistently. Every Retrofit method declares its endpoint and wire request/response types. Use cases coordinate multi-step flows such as passkey registration/authentication and Google/Facebook sign-in; simple operations use the relevant repository directly. Hilt provides the network client, repositories, provider credential adapters, session manager, and token-storage adapter. Timber is used for sanitized event names only. The Compose screen collects ViewModel state and passes it with named callbacks to stateless content, which has a sample-data preview. Password and test-code fields stay local to the UI and are never sent to Timber.

Google Sign-In obtains a provider-issued ID token through Credential Manager; Facebook Login obtains an access token through Meta's SDK. Both tokens are sent only to explicit typed Retrofit methods. Missing app configuration disables the provider action, and there is no stub fallback. OIDC uses AppAuth to discover an external issuer, launch the system browser, generate state and PKCE values, exchange the authorization code, and return the ID token for server verification. The server-issued nonce is carried through the OIDC and Google flows. Provider SDK results are never logged. Passkey registration and sign-in use a dedicated Credential Manager adapter, with the foreground Activity passed only for the duration of a request. Cancellation or provider failure is not redirected to a stub. Android token storage can be selected as in-memory, intentionally unencrypted Preferences DataStore, or DataStore encrypted with AES-GCM using an Android Keystore key. The choice applies to the next sign-in; an active session keeps its current storage mode. Tokens are restored after the backend URL is configured, then checked with the server and refreshed if the access token is no longer active. Reactive refresh is limited to one retry after a protected-profile HTTP 401. Proactive refresh is best-effort while the app process is alive and uses the server-reported lifetime; it is not a background job. Definitive refresh rejection clears the local credentials, while transient transport/server errors keep them. The manifest disables backup, and Android 11 and Android 12+ rules explicitly exclude the token DataStore file from cloud backup and device transfer. Keystore encryption protects persisted bytes at rest, not tokens in a compromised or running app. MFA-pending sign-in responses carry a short-lived challenge ID but no tokens; the ViewModel sends a typed TOTP verification request, and the session manager stores credentials only after successful verification.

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
