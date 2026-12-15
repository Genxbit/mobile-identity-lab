# Feature implementation matrix

“Stubbed” means deterministic learning behavior, not an authentication guarantee. No feature below is currently marked real.

| Feature | Phase 2 status | Real implementation target |
| --- | --- | --- |
| Email/password registration and login | Stubbed; password not stored or validated | Phase 3 |
| Passkey registration/authentication | WebAuthn-shaped options; verification stubbed | Phase 5 |
| Credential Manager | Platform adapter stub | Phase 5 |
| Google Sign-In and nonce | Provider stub; no provider token validation | Phase 6 |
| Facebook Login | Provider stub; no provider token validation | Phase 6 |
| OAuth/OIDC with PKCE | External server boundary only; no sign-in fallback | Phase 6 |
| Session state and protected profile | In-memory session simulation | Phase 3 |
| Token refresh and rotation | Deterministic fake token transitions | Phase 3–4 |
| In-memory token storage | Holds fake tokens in process memory | Phase 4 comparison baseline |
| DataStore token storage | Stub; does not persist | Phase 4 |
| Keystore-encrypted DataStore | Stub; does not persist | Phase 4 |
| Manual/reactive/proactive refresh | UI selection and simulated behavior | Phase 4 |
| MFA enrollment/challenge/verification | Fixed test code `123456` | Phase 7 |
| Account recovery | Fixed test code `123456` | Phase 7 |
| Email verification/change | Fixed test code `123456` | Phase 7 |
| Age Signals account integration | Stub; no age decision | Phase 8 |
| Lab reset/expire/revoke/capabilities | In-memory; disabled unless explicitly enabled | Remains development-only |
| iOS | Reserved | Phase 9 |
