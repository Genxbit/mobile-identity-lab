# Feature implementation matrix

“Stubbed” means deterministic learning behavior, not an authentication guarantee. Implemented behavior is limited to the local Ktor email/session/passkey learning slices and is not production ready.

| Feature | Current status | Next extension |
| --- | --- | --- |
| Email/password registration and login | Implemented for local learning; Argon2id hash and in-memory account only | Phase 4; durable identity storage later |
| Passkey registration/authentication | Android and iOS native client flows use Yubico WebAuthn verification; origin and client mapping tests pass; credential/account/ceremony state is in memory; live device ceremony not verified | Android needs public Digital Asset Links and compatible provider; iOS needs Associated Domains and public AASA association |
| Credential Manager | Android create and discoverable get flows implemented; live Pixel/emulator provider flow not verified | Phase 6 complete; Google Password Manager app/site sharing requires Google Play publication; other provider requirements vary |
| Google Sign-In and nonce | Credential Manager returns a Google ID token; Ktor validates signature, issuer, audience, expiry and one-use nonce; Google client setup required | Phase 7 implemented; configured device test pending |
| Facebook Login | Meta Android SDK returns an access token; Ktor validates it against configured Meta app identity and Graph API; developer app setup required | Phase 7 implemented; configured device test pending |
| OAuth/OIDC with PKCE | AppAuth browser authorization-code flow with discovery, state, PKCE and nonce; Ktor validates the ID token; external issuer setup required | Phase 7 implemented; configured device test pending |
| Session state and protected profile | Implemented with in-memory bearer sessions | Phase 4; persistent session store later |
| Token refresh and rotation | Implemented with opaque random refresh tokens; previous token rejected after rotation but reuse does not revoke the active session | Phase 4; replay/race detection remains future work |
| In-memory token storage | Implemented; lost when the app process ends | Phase 5 |
| DataStore token storage | Implemented as an intentionally unencrypted Preferences DataStore option | Phase 5; learning comparison only |
| Keystore-encrypted DataStore | Implemented with AES-GCM and a non-exportable Android Keystore key | Phase 5; at-rest protection only |
| Manual/reactive/proactive refresh | Manual; reactive only on HTTP 401 with one protected-profile retry; proactive from server expiry while the app process is alive | Phase 5; server sessions remain in memory |
| MFA enrollment/challenge/verification | Implemented local TOTP (RFC 6238) with server-enforced challenges, expiry, attempt limits and replay rejection; secret/session state is in memory only | Durable encrypted secret storage is deferred until persistence is in scope |
| Account recovery | Implemented expiring recovery codes that permit one successful reset, generic responses, attempt/resend limits, Argon2id password update and session revocation; code delivery is simulated in development | Add real delivery only after choosing an email/identity service |
| Email verification | Ten-minute, one-time in-memory state transition with a five-attempt limit; code is disclosed to the same app session and does not prove mailbox access | Real email delivery later |
| Email change | Simulated; remains deferred because identity keys and passkey/provider mappings currently use email | Phase 8 follow-up after stable account IDs |
| Age assurance | Simulated user-selected scenario; API acknowledges it without an age decision or access change | Select a provider before real integration; document its consent, signal semantics, data requirements, and retention |
| Lab reset/expire/revoke/capabilities | Email session reset/expire/revoke controls work in memory; disabled unless explicitly enabled | Remains development-only |

## iOS client

| Phase | Current status | Scope and dependencies |
| --- | --- | --- |
| 10 — Email and profile | Implemented and tested on Simulator | SwiftUI, local HTTPS, verification, pending MFA handling, Keychain restore and refresh scoped to the backend |
| 11 — Explore and Session | Implemented; simulator build and local Ktor journey tested | SwiftUI Home/Explore/Session, server TOTP enrollment and challenge, password recovery, simulated email change and age scenario, in-memory or Keychain tokens, manual/reactive/proactive refresh, rotation, capabilities and development controls |
| 12 — Passkeys | Implemented; public association/device validation pending | AuthenticationServices, Associated Domains/AASA, and Ktor's separate exact iOS origin |
| 13 — Federated sign-in | Not started | Google, Facebook and external OIDC with PKCE. Check token compatibility and record live validation separately. |
