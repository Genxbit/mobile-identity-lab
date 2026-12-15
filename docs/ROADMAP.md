# Implementation roadmap

Phase 2 establishes the complete learning surface with simulated behavior. Later phases improve the demo experience, then replace one implementation slice at a time. Update the [feature matrix](FEATURE_MATRIX.md) only after a real implementation and its tests are complete.

## Phase 2 — Complete lab skeleton (complete)

- Android Compose client and Ktor API cover the planned identity learning flows with explicit simulated behavior.
- Android architecture uses API-family Retrofit interfaces, responsibility-based repositories, focused multi-step use cases, and replaceable platform/session interfaces.
- Contracts, roadmap, architecture, feature matrix, backend contract tests, and Android repository/use-case tests are in place.
- The Pixel LAN workflow was exercised successfully; the app displayed a successful backend health check.

## Phase 3 — Demo-oriented Android UI

- Reshape the technical control screen into clear, guided identity journeys that are easy to demonstrate and understand.
- Use approachable labels, concise explanations, and visible next steps for sign-in, sessions, MFA, account recovery, email changes, and age assurance.
- Keep protocol and implementation details available in optional expandable sections so the lab remains useful for hands-on learning.
- Present simulated outcomes and feature status clearly; never imply that a stub performs real authentication or verification.
- Keep the existing backend contracts and simulated behavior unchanged in this phase. Verify the refreshed experience on a physical Pixel and add previews for screen content.

## Phase 4 — Email identity and session foundation

- Replace demo registration/login with an established identity provider or a deliberately scoped server-side identity implementation.
- Add password policy, email verification, session issuance, refresh and rotation semantics backed by real state and tests.
- Add HTTPS for local and deployed credential flows; remove debug cleartext for any flow carrying credentials.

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
