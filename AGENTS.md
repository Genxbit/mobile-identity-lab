# Mobile Identity Lab

## Project goals

Build an understandable hands-on lab for native mobile identity and CIAM. Prefer small implementations using platform APIs and established security libraries. The Android app and platform-neutral Ktor API are active. The SwiftUI app lives in this monorepo. See the root `README.md` for setup and `docs/ROADMAP.md` for planned work.

## Development guidelines

- Keep implementations small, coherent, and incremental; prefer established platform APIs and security libraries.
- Keep Android `minSdk` at API 28 or later while the native passkey flow depends on Credential Manager.
- Keep simulated behavior explicitly labeled; never imply that stubs verify identities, signatures, or tokens.
- Never log passwords, tokens, authorization codes, passkey challenges, credential IDs/assertions, or recovery/MFA codes. Use only test accounts.
- Require HTTPS for Android and iOS API traffic. Keep cleartext disabled, and use the documented Caddy local-CA workflow for physical-device development.
- Keep lab-only routes disabled unless both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true` are explicitly set for local development.
- Do not silently fall back from a future real authenticator to a stub.
- Avoid dependencies and abstractions without a current need; pin stable versions and document consequential decisions.
- Keep machine-specific URLs, credentials, signing files, and provider configuration out of tracked files.
- Ask the user for explicit approval before creating public endpoints or tunnels, publishing or uploading project data, registering online resources, provisioning external services, or otherwise exposing this project or device to a third party. This includes temporary or free services and test setups. Explain what data or service will be exposed and to whom before asking. Do not treat a general request to set up or test the project as approval for these external actions.

## Android development guidelines

- Keep the Android app in the existing single `android/app` module and follow its current package boundaries: `presentation`, `domain`, `data`, and `di`. Add modules or architectural layers only when the current code demonstrates a need.
- Keep one app module and five responsibility-focused repositories: authentication, session, account, profile, and developer tools. Authentication covers all sign-in methods; do not add provider-specific repositories.
- Call repositories directly for simple operations. Add a use case only when it coordinates steps or owns a business rule; avoid pass-through wrappers.
- Keep Retrofit endpoints and DTOs explicit, group APIs by responsibility, and reuse the configured OkHttp client/runtime API provider. Use Hilt for the existing composition; do not add generic dispatchers or another DI/networking framework.
- Keep `IdentityViewModel` as the `StateFlow`/`viewModelScope` orchestration boundary. Screen wrappers collect state and pass it with named callbacks into stateless content composables.
- Use Material 3, theme colors/typography, and string resources. Add representative previews with sample state/callbacks only—no ViewModel, Hilt, network, platform authenticator, or storage access.
- Keep provider/passkey SDKs behind their existing boundaries and tokens behind `TokenStorage`/`SessionManager`. Use Timber for sanitized action names only; preserve backup exclusions and treat encryption as at-rest protection.
- Test repositories and use cases with unit tests; test platform storage on-device when needed. Prefer the smallest implementation that covers the behavior.

## Server development guidelines

- Keep `Application.module` as the Ktor composition point. Routes handle HTTP concerns; identity rules belong in the existing responsibility-focused services, with simple in-memory implementations for this lab.
- Add explicit routes and typed DTOs for new behavior, then update `docs/api/openapi.yaml`. The generic dispatcher is only for remaining simulated actions. Ktor is a relying party/resource API, never a custom OAuth/OIDC authorization server.
- Keep simulations clearly labeled and real integrations fail-closed. Use Argon2id, Yubico WebAuthn, Nimbus, and OTP libraries for their established purposes; do not implement cryptography directly.
- Bind to loopback by default. Keep lab controls disabled unless both development flags are explicitly set; do not enable destructive controls on untrusted networks or deployed servers.
- Test service rules directly and HTTP contracts with Ktor `testApplication`, including relevant expiry, replay/rotation, MFA, and disabled-control cases. Keep test authenticators out of production paths.
- Keep state in memory and delivery simulated until the roadmap calls for more. Do not add a database, email provider, DI framework, or production infrastructure without a current need.

## iOS development guidelines

- Keep the iOS app in `ios/` with its existing `App`, `Presentation`, `Domain`, `Data`, and `Resources` structure. Keep one responsibility-focused repository per file, not one per provider.
- Use SwiftUI, `async`/`await`, a reusable `URLSession` client, and explicit typed `Codable` REST models over HTTPS. Call repositories directly for simple work; add focused use cases only for coordination or business rules. Construct dependencies at app startup; do not add a DI framework or extra modules without need.
- Keep view state and async orchestration in the existing `@MainActor @Observable` view model. Views render state and forward events; discard stale results when the backend changes.
- Follow native iOS navigation and controls, semantic assets, SF Symbols, and String Catalogs. Check Dynamic Type, VoiceOver, light/dark appearance, and loading/error/cancellation states. Add offline `#Preview` examples with sample state/fakes for screen-level views.
- Keep tokens behind the existing storage boundary, in device-only Keychain items scoped to the HTTPS backend. Serialize refresh and replace rotated token pairs together; retain credentials on transient failures and clear rejected credentials. Test session edges and native flows on simulator/device.

## iOS simulator access

If the sandbox blocks CoreSimulator, retry the affected `xcrun simctl` or `xcodebuild` command with scoped approval outside the sandbox. Check `xcrun simctl list devices booted` and `xcodebuild -project ios/MobileIdentityLab.xcodeproj -scheme MobileIdentityLab -showdestinations` before troubleshooting Xcode or reinstalling runtimes. Use the detected simulator ID for builds and tests. Keep file edits in the workspace sandbox.

## Durable project context

Read [project state](docs/PROJECT_STATE.md), [architecture](docs/ARCHITECTURE.md), [roadmap](docs/ROADMAP.md), [feature matrix](docs/FEATURE_MATRIX.md), [security guidance](docs/SECURITY_GUIDANCE.md), and the [OpenAPI contract](docs/api/openapi.yaml) before changing phase scope or API behavior. Keep the docs index and README current. Keep the Xcode project, app and unit tests under `ios/`.

## Specialist agents

Project-scoped specialist profiles are available in `.codex/agents/`:

- `code_reviewer` (`code-reviewer.toml`) — native Android/iOS code quality and simplicity reviews.
- `security_reviewer` (`security-reviewer.toml`) — identity-security reviews and maintenance of `docs/SECURITY_GUIDANCE.md`.
- `ui_designer` (`ui-designer.toml`) — native Android/iOS UI, accessibility, and usability reviews.

This list is informational, not an instruction to delegate automatically. Invoke an agent by name when the user requests it.
