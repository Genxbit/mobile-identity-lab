# Implementation roadmap

Phase 2 established the complete learning surface with simulated behavior. Phase 3 made that surface demo-oriented. Later phases replace one implementation slice at a time. Update the [feature matrix](FEATURE_MATRIX.md) only after a real implementation and its tests are complete.

## Phase 2 — Complete lab skeleton (complete)

- Android Compose client and Ktor API cover the planned identity learning flows with explicit simulated behavior.
- Android architecture uses API-family Retrofit interfaces, responsibility-based repositories, focused multi-step use cases, and replaceable platform/session interfaces.
- Contracts, roadmap, architecture, feature matrix, backend contract tests, and Android repository/use-case tests are in place.
- The Pixel LAN workflow was exercised successfully; the app displayed a successful backend health check.

## Phase 3 — Demo-oriented Android UI (complete)

- Reshape the technical control screen into clear, guided identity journeys that are easy to demonstrate and understand.
- Use approachable labels, concise explanations, and visible next steps for sign-in, sessions, MFA, account recovery, email changes, and age assurance.
- Keep protocol and implementation details available in optional expandable sections so the lab remains useful for hands-on learning.
- Present simulated outcomes and feature status clearly; never imply that a stub performs real authentication or verification.
- Keep the existing backend contracts and simulated behavior unchanged in this phase.
- Delivered Home, Explore, and Session destinations with guided sign-in, protected profile, session states, and expandable session experiments.
- Added screen-level Compose previews, split route/screen/page/component responsibilities, centralized screen copy in Android resources, and applied a shared Material theme.
- Kept the top app bar responsive to scroll and the main navigation available while scrolling.

## Phase 4 — Email identity and session foundation (next)

- Before implementation, decide whether to use an established identity provider or a deliberately scoped server-side identity implementation; document the choice and its learning tradeoffs.
- Define the real registration, login, email verification, and session boundaries while preserving the current API's platform-neutral shape where practical.
- Plan password policy, session issuance, refresh and rotation semantics, HTTPS for credential flows, and corresponding contract/security tests.
- Replace simulated email registration/login incrementally. Do not silently fall back to the simulated path.

## Phase 5 — Secure Android session handling

- Implement in-memory and DataStore storage comparisons, then Keystore-backed encryption with Android security APIs.
- Implement manual, reactive and proactive refresh behavior and verify rotation/replay/error cases.
- Keep tokens out of logs, UI, analytics, screenshots, and crash reports.

## Phase 6 — Passkeys and Credential Manager

- Choose and document the server WebAuthn library and RP/origin configuration.
- Implement Android Credential Manager creation/get flows and server challenge, origin, RP ID, attestation/assertion, counter and credential checks.
- Replace lab DTO details where actual platform/library contracts require changes; test on a physical Pixel.

## Phase 7 — Federated sign-in and external OIDC/PKCE

- Implement Google and Facebook with their current platform SDKs and server-side token validation.
- Configure an external OAuth/OIDC authorization server; use an established native OIDC client, browser-based authorization, PKCE, state and nonce validation.
- Keep the lab Ktor API as a relying-party/resource API; never add a custom authorization server.

## Phase 8 — Account protection and lifecycle

- Implement MFA enrollment/challenges, recovery, email verification and email change using the selected identity platform.
- Add explicit replay, expiry, rate-limit and account-enumeration learning cases with safe test accounts.

## Phase 9 — Age assurance

- Integrate an approved Age Signals provider/API when selected; document data minimization, consent, and response semantics.
- Do not infer or fabricate age from the demo signal selector.

## Phase 10 — Native iOS client

- Add a Swift/UIKit and Swift Concurrency client against the stable platform-neutral API.
- Use iOS-native authentication and Keychain implementations; keep provider-specific behavior behind platform adapters.

## Completion criteria for a real feature

- Stub is replaced without silent fallback; UI reports real versus simulated behavior accurately.
- Threat model and important choices are documented; secrets remain outside source control and logs.
- Contract, repository/use-case, and platform tests cover success, failure, cancellation/expiry, and rotation/replay where applicable.
- Physical-device behavior is checked for native authentication features.
