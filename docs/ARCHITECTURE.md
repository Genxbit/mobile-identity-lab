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
  VM --> Platform[PlatformAuthenticator interface]
  Platform --> Stub[Deterministic platform stub]
  VM --> Session[SessionManager interface]
  Session --> Storage[TokenStorage interface]
  Storage --> DataStore[Preferences DataStore]
  Storage --> KeyStore[Android Keystore AES-GCM]
```

Android uses five domain repository contracts grouped by responsibility: authentication, session, account, profile, and developer tools. Authentication includes all supported sign-in methods, so adding a provider does not require adding a provider-specific repository. Each contract has its own implementation, while Retrofit methods are grouped into API-family interfaces for authentication, passkeys, providers, sessions, accounts, profile, and backend tools. A singleton API provider shares the configured service set across those repository implementations, so runtime backend URL changes apply consistently. Every Retrofit method declares its endpoint and wire request/response types. Use cases coordinate multi-step flows such as passkey registration/authentication and Google/Facebook sign-in; simple operations use the relevant repository directly. Hilt provides the network client, repositories, platform adapter, session manager, and token-storage adapter. Timber is used for sanitized event names only. The Compose screen collects ViewModel state and passes it with named callbacks to stateless content, which has a sample-data preview. Password and test-code fields stay local to the UI and are never sent to Timber.

Platform authentication and session/token storage are replaceable interfaces. Platform authenticators remain explicit stubs. Android token storage can be selected as in-memory, intentionally unencrypted Preferences DataStore, or DataStore encrypted with AES-GCM using an Android Keystore key. The choice applies to the next sign-in; an active session keeps its current storage mode. Tokens are restored after the backend URL is configured, then checked with the server and refreshed if the access token is no longer active. Reactive refresh is limited to one retry after a protected-profile HTTP 401. Proactive refresh is best-effort while the app process is alive and uses the server-reported lifetime; it is not a background job. Definitive refresh rejection clears the local credentials, while transient transport/server errors keep them. The manifest disables backup, and Android 11 and Android 12+ rules explicitly exclude the token DataStore file from cloud backup and device transfer. Keystore encryption protects persisted bytes at rest, not tokens in a compromised or running app. The local Ktor server keeps session state in memory, so a server restart invalidates client-restored sessions.

## Backend

Ktor exposes `GET /health` and the platform-neutral `/api/v1` routes in [OpenAPI](api/openapi.yaml). Email registration/login, verification, session refresh/rotation, logout, and protected profile use the focused `EmailIdentityService` contract with an `InMemoryEmailIdentityService` implementation. It hashes passwords with Argon2id and stores only opaque token hashes in its in-memory session state. Email verification state is real, while message delivery is simulated by returning the one-time code only in development. All account/session state resets when the process restarts. Other routes still use `IdentityOperationService` and its explicitly simulated stub.

Session expiration, revocation, reset, and capability routes return 404 unless both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true` are explicitly provided to the local server process. The default local startup enables only development email codes: `APP_ENV=development ./gradlew :server:run`. Add `LAB_CONTROLS_ENABLED=true` only on a trusted private network with disposable accounts; these routes are reachable over the LAN HTTPS proxy and can reset state. Never enable them in a deployed environment or on an untrusted network.

## Passkeys and WebAuthn

The options DTOs use WebAuthn-compatible field names and base64url-shaped challenges. The stub's challenges and credential results are not backed by a credential store, and verification never checks attestation, signatures, RP ID, origin, or challenge binding. DTO shape and extension fields will need refinement against the chosen Android Credential Manager and server WebAuthn libraries in the real passkey phase.

## OAuth/OIDC boundary

The lab backend does not implement OAuth or OIDC authorization endpoints. A future Android OIDC adapter should use an established native OIDC client, discover an external issuer, create a PKCE verifier/challenge, launch the system browser, validate `state`/`nonce`, and exchange the returned code directly with that external authorization server. The Ktor API may later accept or validate the resulting provider identity only as a relying-party/resource server; it must not become a custom authorization server. `OidcPkceClient` currently returns `NotConfigured` and never falls back to another login method.

## Development network

Ktor listens on `127.0.0.1:8080`; Caddy terminates local HTTPS on port 8443 and proxies to Ktor. Android requests require HTTPS and cleartext is disabled. The debug app accepts user-installed certificate authorities through Android's debug-only trust override, while certificate and hostname validation stay enabled. See [README setup](../README.md) and the example [Caddyfile](dev/Caddyfile). Production release builds trust system certificates only.
