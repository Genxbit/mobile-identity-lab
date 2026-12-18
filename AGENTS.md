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

### Presentation and navigation

- Keep the single `android/app` module and the existing `presentation`, `domain`, `data`, and `di` packages. Group screens, routes, state, and ViewModels by feature under `presentation/feature/<name>`. Home, Explore, and Session own their tab UI. Give a flow its own package and ViewModel when it has distinct state or a distinct lifetime. Keep feature-only helpers private or in that feature's `components/`. Use `presentation/components/` for stateless controls shared across features and `presentation/theme/` for app-wide styling.
- Keep one controller in `presentation/navigation/AppNavHost.kt`. Register `@Serializable` destinations in feature `NavGraphBuilder` extensions, read arguments with `toRoute()`, and pass screens navigation callbacks. Use `AppNavigator` for current-entry checks and single-top navigation. Preserve tab save/restore and remove the auth graph inclusively on successful sign-in.
- Resolve each ViewModel in the public screen composable and collect its read-only `StateFlow` with `collectAsStateWithLifecycle()`. Use destination scope by default and Activity scope when state must survive navigation across destinations. Keep `IdentityViewModel` focused on shared identity, session, and backend state. Pass state and named callbacks to stateless content. Preview the content with sample values and callbacks so it runs without Hilt, network, platform authenticator, or storage access.
- Keep data flow unidirectional. Use direct ViewModel methods for simple actions and typed values for operation and loading states. Keep normalization and validation in the ViewModel or owning use case. Keep passwords local to the form until submission and pass them through unchanged. Use a nullable `UiText` when one value can express both error presence and content. Reuse the shared fallback and dialog, preserve feature-specific messages, propagate coroutine cancellation, and keep user-cancelled prompts silent.
- Prefer standard Material 3 controls, the existing scaffold and theme, and string resources. Reuse an existing component before adding one. Extract repeated UI when it removes real duplication and preserves styling, accessibility, and behavior. Judge a cleanup across all touched files, including any new helpers.

### Data and session boundaries

- Keep five responsibility-focused repositories covering authentication, session, account, profile, and developer tools. Authentication owns all sign-in methods. Repositories own data access and related coordination across remote and local sources. Call them directly for simple operations. Use a focused use case for a multi-step workflow or business rule, such as backend switching or the protected-profile retry.
- Keep Retrofit endpoints and DTOs explicit, group APIs by responsibility, and reuse Hilt, the configured OkHttp client, and the runtime API provider. Reuse a response DTO when it already fits the caller. Map it when the consumer needs a different contract, such as the token-free session snapshot.
- Keep restore, refresh, sign-out, and credential clearing in the session repository. Keep refresh scheduling in `ProactiveSessionRefresh` and use the shared session lock for backend changes. Guard backend- or session-scoped results against stale updates. Keep provider and passkey SDKs behind their adapters and credentials behind `TokenStorage` and `SessionManager`. Preserve backup exclusions and use Timber only for sanitized action names.

### Verification

- Run `./gradlew :android:app:assembleDebug :android:app:testDebugUnitTest` for Android code changes. Run the relevant emulator tests when touching back-stack behavior, Session controls, or platform storage. Prefer focused regression tests for changed behavior and check affected screens for loading, retry, and cancellation where applicable.

## Server development guidelines

- Keep `Application.module` as the Ktor composition point. Routes handle HTTP concerns; identity rules belong in the existing responsibility-focused services, with simple in-memory implementations for this lab.
- Add explicit routes and typed DTOs for new behavior, then update `docs/api/openapi.yaml`. The generic dispatcher is only for remaining simulated actions. Ktor is a relying party/resource API, never a custom OAuth/OIDC authorization server.
- Keep simulations clearly labeled and real integrations fail-closed. Use Argon2id, Yubico WebAuthn, Nimbus, and OTP libraries for their established purposes; do not implement cryptography directly.
- Bind to loopback by default. Keep lab controls disabled unless both development flags are explicitly set; do not enable destructive controls on untrusted networks or deployed servers.
- Test service rules directly and HTTP contracts with Ktor `testApplication`, including relevant expiry, replay/rotation, MFA, and disabled-control cases. Keep test authenticators out of production paths.
- Keep state in memory and delivery simulated until the roadmap calls for more. Do not add a database, email provider, DI framework, or production infrastructure without a current need.

## iOS development guidelines

### Presentation and navigation

- Keep the existing `App`, `Presentation`, `Domain`, `Data`, and `Resources` structure. Group screens and feature-specific helpers in the existing `Presentation` feature folders, including Home, Explore, Session, and Developer Tools. Keep single-feature helpers private or in their feature folder. Use `Presentation/Components` for views and modifiers shared across features.
- Keep shared identity and session orchestration in the existing `@MainActor @Observable` model, owned by `IdentityRoot`. Pass state and actions explicitly. Use `@State` for local drafts and presentation state, and `@Binding` or `@Bindable` for values a view edits. Add a feature model when a workflow has distinct state, async work, or a lifetime that warrants it. Keep validation and normalization with the owning model or use case. Keep passwords local to the form until submission and pass them through unchanged.
- Use SwiftUI's `TabView`, `NavigationStack`, and native sheet presentation. Keep navigation decisions in the owning tab or feature and pass actions to reusable content. Use typed values for destinations and actions where they drive behavior, such as sign-in method selection. Keep display labels in the String Catalog and preserve Back, dismissal, and tab behavior.
- Prefer native controls, existing shared styling, semantic assets, and SF Symbols. Extract repeated views or modifiers when they reduce duplication across the touched files. Use the existing typed loading actions and let optional error content drive alert presentation. Share alert wiring where behavior matches, while preserving feature messages, dismissal behavior, and silent cancellation. Use sample values or offline fakes in `#Preview`, with no live network, persistent storage, or native authorization prompts.

### Data and session boundaries

- Construct dependencies at app startup and pass them through initializers. Keep repositories grouped by responsibility, with authentication covering all providers. Use Swift concurrency, the reusable HTTPS `URLSession` client, and explicit `Codable` REST models. Reuse models when they fit the caller. Call repositories directly for simple work and add focused use cases for coordination or business rules.
- Keep restore and refresh policy in the existing `SessionUseCase` and give refresh scheduling one owner. Discard stale results after backend changes and keep session UI state token-free. Keep persisted tokens in device-only Keychain items scoped to the HTTPS backend. Serialize refresh and replace rotated token pairs together. Retain credentials on transient failures and clear rejected credentials.

### Verification

- Run the `MobileIdentityLab` scheme's unit tests for iOS code changes. Check affected flows on a simulator or device, especially navigation, loading, retry, and cancellation. For UI changes, check Dynamic Type, VoiceOver, and light and dark appearance. Use the [local Ktor journey](README.md#learn-and-verify) when a change affects app-to-server behavior.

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
