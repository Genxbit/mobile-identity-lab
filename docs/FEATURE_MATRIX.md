# Feature implementation matrix

“Stubbed” means deterministic learning behavior, not an authentication guarantee. Implemented behavior is limited to the local Ktor email/session learning slice and is not production ready.

| Feature | Current status | Next extension |
| --- | --- | --- |
| Email/password registration and login | Implemented for local learning; Argon2id hash and in-memory account only | Phase 4; durable identity storage later |
| Passkey registration/authentication | WebAuthn-shaped options; verification stubbed | Phase 6 |
| Credential Manager | Platform adapter stub | Phase 6 |
| Google Sign-In and nonce | Provider stub; no provider token validation | Phase 7 |
| Facebook Login | Provider stub; no provider token validation | Phase 7 |
| OAuth/OIDC with PKCE | External server boundary only; no sign-in fallback | Phase 7 |
| Session state and protected profile | Implemented with in-memory bearer sessions | Phase 4; persistent session store later |
| Token refresh and rotation | Implemented with opaque random refresh tokens; previous token rejected after rotation but reuse does not revoke the active session | Phase 4; replay/race detection remains future work |
| In-memory token storage | Implemented for the current Android session flow | Phase 4 baseline |
| DataStore token storage | Stub; does not persist | Phase 5 |
| Keystore-encrypted DataStore | Stub; does not persist | Phase 5 |
| Manual/reactive/proactive refresh | Manual refresh uses the server contract; reactive/proactive behavior remains limited | Phase 5 |
| MFA enrollment/challenge/verification | Fixed test code `123456` | Phase 8 |
| Account recovery | Fixed test code `123456` | Phase 8 |
| Email verification | Ten-minute, one-time in-memory state transition; code is disclosed to the same app session and does not prove mailbox access | Phase 4 demo; real email delivery later |
| Email change | Fixed test code `123456` | Phase 8 |
| Age Signals account integration | Stub; no age decision | Phase 9 |
| Lab reset/expire/revoke/capabilities | Email session reset/expire/revoke controls work in memory; disabled unless explicitly enabled | Remains development-only |
| iOS | Reserved | Phase 10 |
