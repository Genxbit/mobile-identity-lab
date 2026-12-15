# Project state

## Current checkpoint

**Phase 1 foundation — complete.** The repository has an Android identity-focused Compose app, a minimal Ktor backend, and a reserved `ios/` directory. The Android app checks backend connectivity through `GET /health`; this is infrastructure scaffolding, not an authentication feature.

## Implemented

- Android: Kotlin, Jetpack Compose, Hilt, Coroutines and StateFlow.
- Android networking: a Retrofit service backed by a Hilt-provided OkHttp client.
- Android structure: identity screen and ViewModel, a backend-connection use case, and one extensible `IdentityRepository`.
- Android logging: Timber is planted in debug builds. Do not log request/response bodies or authentication data.
- Backend: Kotlin/Ktor `GET /health`, returning `{"status":"ok"}`.
- Local device access: emulator default URL and a Gradle property for direct Wi-Fi testing on a physical device. No machine-specific IP is checked in.
- iOS: directory reserved; no implementation yet.

## Not implemented

Authentication and CIAM flows are out of scope until a later phase is agreed. This includes passkeys, social login, OAuth/OIDC, token storage/refresh, MFA, account recovery, email management, and age assurance.

## Next open decision

Choose the first learning flow for Phase 2 before adding authentication code. Keep the existing server health endpoint as a connectivity probe; describe future identity APIs separately in the API contract when their behavior is defined.

## Related documents

- [Architecture](ARCHITECTURE.md)
- [Backend API contract](api/openapi.yaml)
- [Phase 1 setup](../README.md)
