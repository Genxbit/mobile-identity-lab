# Implementation roadmap

Phases 2–8 established the learning surface, demo UI, local identity/session foundation, Android token storage, passkeys, federated/OIDC sign-in, account recovery, and authenticator MFA. Email change and age assurance remain simulated. Keep future changes within the named phase, and update the [feature matrix](FEATURE_MATRIX.md) when implementation and tests are complete.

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

## Phase 4 — Email identity and session foundation (complete)

- Selected a deliberately scoped Ktor-managed identity path to keep the phase aligned with the lab roadmap and avoid additional CIAM/provider integrations.
- Added Argon2id password hashing, local in-memory account state, a one-time email verification transition, opaque access/refresh tokens, refresh rotation, logout, and a bearer-protected profile.
- Added Caddy local HTTPS guidance and Android network security configuration. Android cleartext requests are rejected.
- Email delivery is simulated by exposing the one-time verification code only in local development. No database, rate limiting, external email service, or production deployment support was added.
- Kept passkeys, federated providers, OIDC/PKCE, MFA, recovery, email changes, and age assurance as explicit stubs.
- Added backend tests for registration/login, verification, protected profile, refresh rotation, and logout; Android repository/use-case behavior and app build checks remain part of the phase.

## Phase 5 — Secure Android session handling (complete)

- Added in-memory, intentionally unencrypted Preferences DataStore, and AES-GCM DataStore encrypted with an Android Keystore key. Storage mode selection applies to the next sign-in; active tokens do not move between stores.
- Restores persisted credentials after backend configuration, validates the session, and attempts refresh when access credentials are no longer active. Invalid refresh credentials clear local tokens; transient failures retain them.
- Added manual refresh, reactive refresh after protected-profile HTTP 401 with one retry, and best-effort in-process proactive refresh based on the server expiry. No background scheduling was added.
- Added Pixel instrumentation coverage for DataStore and encrypted token restoration, clear behavior, and ciphertext tamper rejection. Android unit tests and debug build pass.
- Android backup is disabled, with explicit Android 11 and Android 12+ exclusions for the token DataStore file. Tokens never appear in application logs or the UI. Keystore encryption is an at-rest learning exercise, not protection against a compromised running app.
- Limitations: Ktor account/session state remains in memory; restarting the server invalidates restored tokens. Refresh-family revocation on reuse, durable server sessions, and broader concurrent-session policy remain future learning topics.

## Phase 6 — Passkeys and Credential Manager (complete)

- Android `minSdk` is API 28, matching Credential Manager passkey support.
- Implemented Credential Manager passkey creation and discoverable sign-in, focused passkey API routes, and Yubico `webauthn-server-core` 2.10.1 verification.
- Registration requires a verified signed-in account; challenge state is short-lived and single-use; session issuance follows successful assertion verification.
- Account, credential public-key data and ceremony state are in memory. Google/Facebook/OIDC and other lab simulations remain unchanged.
- Documented the prerequisites for native passkey testing on either a physical device or emulator. Both require a publicly reachable HTTPS Digital Asset Links association, the matching app package/signing certificate, a matching RP ID and Android origin, and a credential provider that accepts the installed app build. An emulator does not bypass these requirements.
- The RP domain is only for the app association; the Ktor API can remain local. Use the Mac's LAN URL through Caddy on a Pixel and `https://10.0.2.2:8443` from an emulator.
- Backend contract/security tests and Android repository/use-case tests pass; the debug build passes and the app launched on the API 37 Pixel. A real Credential Manager passkey registration/sign-in was not completed because no public association and accepting provider were configured. Google documents a Google Play publication requirement for Google Password Manager app/site credential sharing; other providers may have different requirements. This provider-specific device validation remains an explicit follow-up, not a blocker for completing the implementation phase.

## Phase 7 — Federated sign-in and external OIDC/PKCE (implemented; provider setup pending)

- Google uses Credential Manager to obtain an ID token; Facebook uses Meta's Android Login SDK. The UI hides provider actions until local Android client values are present.
- Ktor validates Google/OIDC signatures and claims with Nimbus and checks Facebook access tokens with Meta. Provider subject IDs map to in-memory accounts only when email is verified; no email-based auto-linking is allowed.
- OIDC uses AppAuth discovery and the system browser with authorization code, generated PKCE/state, nonce, and token exchange. The Ktor API validates the ID token and issues the lab session; it is not an authorization server.
- API contracts are typed; provider tokens are never logged. Missing configuration fails closed, and no provider falls back to a stub.
- Automated server and Android contract/use-case tests plus the debug build pass. Live provider testing remains pending until the operator configures provider applications and the external OIDC issuer/redirect URI; no external resources were provisioned for this phase.

## Phase 8 — Account protection and lifecycle (complete)

- **8A — Recovery and verification:** Replace the generic dispatcher with explicit Ktor contracts for account recovery. Use short-lived, one-use codes; generic responses for known/unknown emails; bounded attempts/resends; Argon2id password replacement; and revoke active sessions. Keep delivery simulated and codes development-only. Apply attempt limits to registration email verification.
- **8B — Authenticator MFA:** Enroll an authenticated account with RFC 6238 TOTP, activate enrollment only after code confirmation, and require MFA after every supported sign-in method when enabled. MFA challenges expire, limit attempts, and reject replayed time steps. Do not issue access/refresh tokens before verification.
- Keep TOTP secrets, accounts, challenges, and sessions in memory for this learning phase. No recovery codes; lost authenticator access is handled by local lab reset. Do not implement cryptography directly.
- Keep email change simulated. Defer a real email change until stable account IDs replace email as the key for accounts, sessions, passkeys, and provider mappings.
- Test generic recovery responses, expiration, attempt limits, password replacement/session revocation, TOTP enrollment, challenge handling, and replay rejection.
- Delivered explicit typed Ktor routes and Retrofit contracts for TOTP enrollment/confirmation, MFA verification, and password recovery; removed MFA/recovery from the generic simulated dispatcher.
- The Compose flow sets up an authenticator for a signed-in account, prompts for an authenticator code on subsequent sign-ins, and collects a replacement password during recovery. The client never sends a user-selected MFA requirement.
- Backend tests cover recovery response consistency, password replacement, session revocation, recovery/email verification attempt limits, TOTP enrollment, challenge expiry, attempt limits, and replay rejection. Backend tests, Android unit tests, and the debug APK build pass.
- Email change remains a stub until accounts, sessions, passkeys, and provider mappings use stable account IDs instead of email keys. No real email delivery, database, external service, or recovery-code system was added.

## Phase 9 — Age assurance simulation (complete)

- The user selects a demo scenario, and the API acknowledges it without verifying age, linking a provider account, or changing access.
- Real provider integration is deferred. Select and approve an age assurance provider/API first, then document its consent flow, supported regions, returned signal semantics, data requirements, and retention before implementation.
- No external provider has been selected, registered, or provisioned. Do not treat client-selected values as evidence or infer/fabricate age.

## Phase 10 — SwiftUI foundation and first iOS journey (complete)

Across Phases 10–13, reuse the [Android journeys and artwork](design/phase-3-android/README.md) with native SwiftUI navigation, controls, alerts and SF Symbols. Use String Catalogs and shared semantic colors. Check light and dark appearance, Dynamic Type and VoiceOver as each screen lands. Include offline previews for each screen and relevant loading and error states.

- Delivered one [iOS 17+ Xcode project](../README.md#ios) with SwiftUI, typed repositories, Keychain sessions and Swift Testing.
- Home supports HTTPS connection checks, registration with simulated code delivery, interrupted verification, verified sign-in, protected profile and logout. MFA stays locked until Phase 11.
- Session restoration and manual refresh preserve credentials on transient failures and clear rejected refresh tokens. Eight tests passed on iPhone 17 Simulator including the live Ktor journey. See [project state](PROJECT_STATE.md) for validation limits.

## Phase 11 — Complete the iOS demo journeys

- Complete Home, Explore and Session. Add TOTP enrollment, confirmation and challenge verification for every sign-in method, plus password recovery. Clearly label simulated code delivery, email change and age assurance.
- Offer in-memory or Keychain storage, manual refresh, one reactive retry after a profile 401, proactive refresh while running and a rotation toggle. Keep session experiments together and distinguish clearing local credentials from server logout.
- Add feature status, a sanitized event log and development-only expiration, revocation and reset when enabled by Ktor. Test challenge expiry, recovery, rotation, concurrent refresh attempts and disabled controls.

**Status: Implemented and design-aligned.** Home now leads to a sign-in method chooser; Explore presents five focused journeys; Session has signed-out/active/expired states and keeps experiments under a collapsed section. Developer tools hold backend settings, feature status, activity and reset. The screen hierarchy and artwork follow the Android mockups while using SwiftUI navigation and SF Symbols. Simulator visual review, build and all 15 iOS tests passed, including the local Ktor journey. Physical iPhone, VoiceOver and authenticator-app checks remain follow-up validation.

## Phase 12 — Native iOS passkeys

- Use AuthenticationServices for verified-account registration and discoverable sign-in. Map the existing WebAuthn options and results at the adapter boundary. Keep verification in Ktor with Yubico.
- Extend Ktor to accept an exact configured iOS RP web origin independently from Android’s APK-key origin. Test both configured origins and reject unexpected origins while retaining the shared RP ID.
- Configure the Associated Domains `webcredentials` entitlement from local signing settings. Document the required public `/.well-known/apple-app-site-association` file and matching app identifier. The local API may continue to use Caddy.
- Test option parsing/encoding, API endpoint sequences, malformed responses, server rejection, and session handling after passkey sign-in. Reuse the view model's existing cancellation handling. Do not silently fall back to another method.

**Status: Implemented; public domain association and live device ceremony remain pending.** iOS uses AuthenticationServices for registration and discoverable sign-in, and Ktor verifies both configured iOS and Android origins. Local automated tests cover request mapping and origin rejection. No AASA file was published and no external domain configuration was changed.

## Phase 13 — Federated sign-in and iOS demo completion

Check each SDK’s output against Ktor before wiring up its adapter. Reuse typed endpoints where compatible and document any necessary contract changes.

- **Google** — Verify the server nonce reaches the ID token and its audience matches Ktor’s configuration.
- **Facebook** — Check access token availability and Limited Login behavior. Ktor currently accepts an access token only. Keep unsupported token types disabled until a matching verifier exists.
- **OIDC** — Use the system browser and authorization code flow with PKCE, state and nonce. Check the iOS client ID, registered redirect URI and accepted audience. Ktor remains the relying party.

Keep configuration local and disable unconfigured methods without simulated fallback. Sign in with Apple is optional future work. Obtain explicit approval before registering services or publishing domain associations.

**Demo completion** requires all planned journeys, clear simulation labels, accessible loading, error and cancellation states, passing builds and focused tests. Update the iOS setup guide, project state and feature matrix. Record simulator and device results separately from any live provider or domain checks still pending.

**Status: Implemented; provider setup and live validation pending.** iOS uses Google Sign-In with a Ktor-issued nonce, Meta Login with access-token-only support, and AppAuth OIDC authorization code with PKCE, state and nonce. Provider values come from ignored `ios/Signing.local.xcconfig`; unconfigured methods stay disabled. Facebook Limited Login is explicitly unsupported by the current Ktor contract. Automated client tests cover nonce ordering, typed exchanges and rejection of simulated nonces. No provider apps, accounts or external services were registered or provisioned.

## Completion criteria for a real feature

- Stub is replaced without silent fallback; UI reports real versus simulated behavior accurately.
- Threat model and important choices are documented; secrets remain outside source control and logs.
- Contract, repository/use-case, and platform tests cover success, failure, cancellation/expiry, and rotation/replay where applicable.
- Physical-device or emulator behavior is checked for native authentication features where the required provider and external configuration are available. If they are not, complete the code phase only after its automated tests pass and record the exact unverified device/provider requirement as a follow-up.
