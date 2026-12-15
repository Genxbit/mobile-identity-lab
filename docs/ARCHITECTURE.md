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
```

Android uses five domain repository contracts grouped by responsibility: authentication, session, account, profile, and developer tools. Authentication includes all supported sign-in methods, so adding a provider does not require adding a provider-specific repository. Each contract has its own implementation, while Retrofit methods are grouped into API-family interfaces for authentication, passkeys, providers, sessions, accounts, profile, and backend tools. A singleton API provider shares the configured service set across those repository implementations, so runtime backend URL changes apply consistently. Every Retrofit method declares its endpoint and wire request/response types. Use cases coordinate multi-step flows such as passkey registration/authentication and Google/Facebook sign-in; simple operations use the relevant repository directly. Hilt provides the network client, repositories, platform adapter, session manager, and token-storage adapter. Timber is used for sanitized event names only. The Compose screen collects ViewModel state and passes it with named callbacks to stateless content, which has a sample-data preview. Password and test-code fields stay local to the UI and are never sent to Timber.

Platform authentication and session/token storage are replaceable interfaces. Phase 2 binds explicit stubs. The in-memory adapter only holds fake lab tokens in process memory; DataStore and Keystore-encrypted DataStore selections report that persistence is not implemented. They must not be presented as secure storage until the real adapters are built and tested.

## Backend

Ktor exposes `GET /health` and the platform-neutral `/api/v1` routes in [OpenAPI](api/openapi.yaml). A single `IdentityOperationService` interface is backed by `StubIdentityOperationService`, which keeps test account identifiers, session state, and feature flags in memory. It does not store passwords or validate platform credentials. Its tokens and demo codes are explicitly fake. State resets when the process restarts.

Session expiration, revocation, reset, and capability routes return 404 unless both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true` are explicitly provided to the local server process. Do not enable this control surface in a deployed environment. For local startup, use `APP_ENV=development LAB_CONTROLS_ENABLED=true ./gradlew :server:run`.

## Passkeys and WebAuthn

The options DTOs use WebAuthn-compatible field names and base64url-shaped challenges. The stub's challenges and credential results are not backed by a credential store, and verification never checks attestation, signatures, RP ID, origin, or challenge binding. DTO shape and extension fields will need refinement against the chosen Android Credential Manager and server WebAuthn libraries in the real passkey phase.

## OAuth/OIDC boundary

The lab backend does not implement OAuth or OIDC authorization endpoints. A future Android OIDC adapter should use an established native OIDC client, discover an external issuer, create a PKCE verifier/challenge, launch the system browser, validate `state`/`nonce`, and exchange the returned code directly with that external authorization server. The Ktor API may later accept or validate the resulting provider identity only as a relying-party/resource server; it must not become a custom authorization server. `OidcPkceClient` currently returns `NotConfigured` and never falls back to another login method.

## Development network

The Ktor server listens on port 8080. Emulators use `10.0.2.2`; physical devices connect directly to the development machine's current Wi-Fi IP using `apiBaseUrl`. No developer-specific IP is checked in. Android cleartext HTTP is enabled only in the debug manifest for local development; use HTTPS before sending real credentials or tokens.
