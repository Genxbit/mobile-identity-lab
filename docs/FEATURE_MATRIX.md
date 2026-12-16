# Feature implementation matrix

“Stubbed” means deterministic learning behavior, not an authentication guarantee. Implemented behavior is limited to the local Ktor email/session/passkey learning slices and is not production ready.

| Feature | Current status | Next extension |
| --- | --- | --- |
| Email/password registration and login | Implemented for local learning; Argon2id hash and in-memory account only | Phase 4; durable identity storage later |
| Passkey registration/authentication | Implemented with Yubico WebAuthn verification; synthetic P-256 signature tests pass; credential/account/ceremony state is in memory; live device ceremony not verified | Phase 6 complete; device/provider validation requires public Digital Asset Links and a compatible provider |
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
| MFA enrollment/challenge/verification | Fixed test code `123456` | Phase 8 |
| Account recovery | Fixed test code `123456` | Phase 8 |
| Email verification | Ten-minute, one-time in-memory state transition; code is disclosed to the same app session and does not prove mailbox access | Phase 4 demo; real email delivery later |
| Email change | Fixed test code `123456` | Phase 8 |
| Age Signals account integration | Stub; no age decision | Phase 9 |
| Lab reset/expire/revoke/capabilities | Email session reset/expire/revoke controls work in memory; disabled unless explicitly enabled | Remains development-only |
| iOS | Reserved | Phase 10 |
