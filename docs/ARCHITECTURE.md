# Architecture

## Current Android request path

```mermaid
flowchart LR
    View[IdentityScreen] --> VM[IdentityViewModel<br/>StateFlow]
    VM --> UC[CheckBackendConnectionUseCase]
    UC --> IR[IdentityRepository]
    IR --> Impl[IdentityRepositoryImpl]
    Impl --> API[IdentityApiService<br/>Retrofit]
    API --> HTTP[OkHttpClient]
    HTTP --> Server[Ktor GET /health]
```

The `IdentityRepository` is the Android domain boundary for identity operations and is intentionally the only repository. The current backend connection check is a small initial operation; future identity operations can extend this repository and its API service instead of introducing a health-specific repository.

Hilt binds `IdentityRepository` to `IdentityRepositoryImpl` and provides a shared OkHttp client, Retrofit, and the API service. Retrofit handles the suspend HTTP call. The ViewModel owns UI state and exposes it as `StateFlow`; Compose collects it with lifecycle awareness. Timber uses a debug tree only and logs outcomes without logging response bodies or credentials.

Cleartext HTTP is enabled only in the Android debug manifest for local development. Release builds use Android's default cleartext restriction.

## Backend

The Ktor server listens on port 8080 by default (or the `PORT` environment variable). Phase 1 has one endpoint, `GET /health`; see the [OpenAPI contract](api/openapi.yaml). It verifies backend reachability and carries no identity data. Emulators use `10.0.2.2`; physical devices can connect directly to the development machine's Wi-Fi IP by setting the `apiBaseUrl` Gradle property. The machine-specific address stays out of checked-in configuration.

## Future boundaries

The iOS implementation is reserved for a later phase. Do not add authentication providers, token abstractions, or production infrastructure until a learning flow is selected and its contract is documented.
