# Mobile Identity Lab

## Project goals

Build an understandable hands-on lab for native mobile identity and CIAM. Prefer small implementations using platform APIs and established security libraries. The Android app and platform-neutral Ktor API are active. The SwiftUI app lives in this monorepo. See the root `README.md` for setup and `docs/ROADMAP.md` for planned work.

## Development guidelines

- Keep one coherent Android identity architecture and implement incrementally.
- Keep Android `minSdk` at API 28 or later while the native passkey flow depends on Credential Manager.
- Keep simulated behavior explicitly labeled; never imply that stubs verify identities, signatures, or tokens.
- Never log passwords, tokens, authorization codes, passkey challenges, credential IDs/assertions, or recovery/MFA codes. Use only test accounts.
- Require HTTPS for Android and iOS API traffic. Keep cleartext disabled, and use the documented Caddy local-CA workflow for physical-device development.
- Keep lab-only routes disabled unless both `APP_ENV=development` and `LAB_CONTROLS_ENABLED=true` are explicitly set for local development.
- Do not silently fall back from a future real authenticator to a stub.
- Prefer real platform APIs and established security libraries when a feature's real implementation phase begins.
- Avoid dependencies and abstractions without a current use; pin stable versions and document consequential decisions.
- Keep machine-specific URLs, credentials, signing files, and provider configuration out of tracked files.
- Ask the user for explicit approval before creating public endpoints or tunnels, publishing or uploading project data, registering online resources, provisioning external services, or otherwise exposing this project or device to a third party. This includes temporary or free services and test setups. Explain what data or service will be exposed and to whom before asking. Do not treat a general request to set up or test the project as approval for these external actions.
- Keep screen-level Compose UI stateless: collect state in the screen/ViewModel wrapper and pass state plus callbacks into content composables.
- Add a representative `@Preview` for every screen-level content composable. Previews must use sample state and callbacks without a ViewModel, Hilt, network access, or other runtime services.
- For SwiftUI screens, keep views focused on rendering and user events, inject dependencies through initializers from an app composition root, and add representative `#Preview` examples with sample state/fakes and no network or Keychain access. Do not add a DI framework without a demonstrated need.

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
