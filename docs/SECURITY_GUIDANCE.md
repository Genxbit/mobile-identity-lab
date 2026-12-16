# Security guidance and control matrix

## Purpose and scope

This document records security guidance relevant to the Mobile Identity Lab and
tracks how planned controls map to the project roadmap. It supports learning and
review; it is not a certification, audit opinion, or claim of legal or
regulatory compliance.

The security reviewer should update this document when requested to perform a
security review or when a relevant implementation or authoritative source
changes. Keep guidance concise, phase-aware, and tied to evidence in this
repository. Do not record a security claim without checking and linking its
source. Prefer authoritative platform documentation, standards, and security
frameworks. Record the source version or publication where available and the
date it was checked.

## Current project context

Phases 2–6 are complete; Phase 7 implementation is in place and provider setup/device validation remains pending. Email/password, session endpoints, passkey verification, and configured provider token validation use local Ktor implementations with in-memory account/session/credential state. Email delivery and non-provider roadmap flows remain simulated. Do not describe a simulated control as effective security protection.

## Matrix conventions

Use these status values:

- **Not started** — planned, with no implementation evidence.
- **In progress** — implementation or review is underway.
- **Implemented** — implemented and supported by relevant evidence; this does
  not by itself mean the control is effective in all contexts.
- **Simulated** — represented by a lab stub only; it provides no real security
  guarantee.
- **Not applicable** — explain why it does not apply to this project or phase.

For each row, link the authoritative source and evidence or gap. Map the row to
the applicable roadmap phase(s). Recheck sources when platform APIs or standards
may have changed. The matrix tracks project controls and must not be presented
as a compliance certification.

## Security control matrix

| Control/domain | Source (title, version, link) | Roadmap phase | Expected behavior | Status | Evidence or gap | Last reviewed |
|---|---|---|---|---|---|---|
| Password storage | [OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html), checked 2026-12-15 | 4 | Store passwords only with a salted, adaptive password hash | Implemented for the local learning service | `InMemoryEmailIdentityService` uses Argon2id at 19 MiB, t=2, p=1; users/hashes are in memory and disappear at restart. No production hardening claim. | 2026-12-15 |
| Password length and authentication errors | [NIST SP 800-63B-4](https://pages.nist.gov/800-63-4/sp800-63b.html), checked 2026-12-15; [OWASP Authentication Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html), checked 2026-12-15 | 4 | Use a 15-character minimum for single-factor passwords and generic authentication errors | Partially implemented | The server enforces 15 Unicode code points and uses a generic login error. Registration still returns a conflict for an existing email; password blocklists and rate limiting are absent. This is local-only. | 2026-12-15 |
| Android transport security | [Android Network Security Configuration](https://developer.android.com/privacy-and-security/security-config), checked 2026-12-15 | 4 | Require TLS and keep custom CA trust limited to debug | Implemented with a debug-only trust caveat | Cleartext disabled; debug overrides trust every user-installed CA for HTTPS, not only Caddy's CA. Hostname checks remain enabled. README warns to remove development CAs after testing. | 2026-12-15 |
| Session token handling | [OWASP Session Management Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html), checked 2026-12-15 | 4–5 | Use unpredictable session credentials, expire them, rotate refresh credentials, and keep client tokens protected | Partially implemented | Server issues opaque random tokens, stores token hashes, expires sessions, and rejects a reused rotated token. Reuse does not revoke the active session family. Android offers in-memory, unencrypted DataStore and Keystore-encrypted DataStore modes. Persistence and broader replay/race tests remain future work. | 2026-12-15 |
| Local development TLS | [Caddy TLS internal issuer](https://caddyserver.com/docs/caddyfile/directives/tls), checked 2026-12-15 | 4 | Trust local CA only on intentionally configured development clients | Implemented for documented local setup | Caddy configuration is in `docs/dev/Caddyfile`; its private CA material is machine-local and ignored. Pixel user trust setup and debug-wide user-CA caveat are documented in README. | 2026-12-15 |
| Android token storage | [DataStore](https://developer.android.com/topic/libraries/architecture/datastore), [Android cryptography](https://developer.android.com/privacy-and-security/cryptography), [Security Crypto release notes](https://developer.android.com/jetpack/androidx/releases/security), and [Auto Backup](https://developer.android.com/identity/data/autobackup), checked 2026-12-15 | 5 | Make persistence choices explicit; protect persisted credentials with Android Keystore when selected; do not restore credentials on a different device | Implemented for lab comparison | In-memory, unencrypted Preferences DataStore, and AES-GCM DataStore using a non-exportable Android Keystore key. The deprecated Security Crypto APIs were not adopted. `allowBackup=false` plus explicit rules exclude the token DataStore file from cloud backup and device transfer. Pixel instrumentation tests exercise storage recreation and tamper rejection. Keystore protects data at rest; it does not protect a compromised/running app. | 2026-12-15 |
| Android refresh lifecycle | [OWASP Session Management Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html), checked 2026-12-15 | 5 | Rotate refresh credentials, refresh only under documented triggers, clear invalid credentials, and preserve credentials on transient failures | Implemented for the local lab contract | Manual refresh; reactive refresh only on protected-profile HTTP 401 with one retry; proactive refresh uses the API expiry and only runs while the app process is alive. HTTP 401 clears local session credentials; transport and server errors preserve them. Server data remains in memory. | 2026-12-15 |
| Android passkey credential flow | [Android passkey setup](https://developer.android.com/identity/passkeys/create-passkeys), [Credential Manager prerequisites](https://developer.android.com/identity/credential-manager/prerequisites), and [Google credential-sharing codelab](https://codelabs.developers.google.com/seamless-credential-sharing), checked 2026-12-15; [Yubico WebAuthn Server 2.10.1](https://developers.yubico.com/java-webauthn-server/JavaDoc/webauthn-server-core/2.10.1/com/yubico/webauthn/RelyingParty.html) | 6 | Use Credential Manager; bind ceremonies to RP ID/origin/account; verify challenges, signatures and user verification with an established library | Implemented; live provider validation pending | Android create/get and Yubico server verification paths are implemented. Tests use a test-only synthetic P-256 authenticator that generates real credential signatures; success, invalid challenge, origin/RP mismatch, tampered assertion, expiry, replay, account binding, and verified-account requirements are covered. Only public key material is stored. Attestation trust is not evaluated, and state is lost on restart. A real Pixel/emulator provider ceremony remains unverified: both need a public Digital Asset Links association and a compatible provider; Google Password Manager app/site sharing requires Play publication. | 2026-12-15 |
| Email verification delivery | No email provider selected | 4, 8 | Deliver a short-lived, single-use verification challenge out of band | Simulated | Code is returned to the same app session and is not proof of mailbox possession. Local transition expires after ten minutes and is single-use. No real email or verification-attempt limit is implemented. | 2026-12-15 |
| Google ID token verification | [Google Credential Manager sign-in guide](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation) and [Google backend ID token verification](https://developers.google.com/identity/sign-in/android/backend-auth), checked 2026-12-16 | 7 | Obtain a Google ID token with Credential Manager and verify signature, issuer, audience, expiry and nonce on the backend | Implemented; provider setup/device validation pending | Android includes a configured Google ID token client. Ktor uses Nimbus/JWKS validation and one-use server nonce. Verified email is required, existing accounts are not automatically linked, and key retrieval requires HTTPS without redirects. Deterministic tests cover signature, issuer, audience, expiry and nonce replay. Client ID configuration and Google Console setup are operator supplied. | 2026-12-16 |
| Facebook Login token verification | [Meta Android Login documentation](https://developers.facebook.com/docs/facebook-login/android/v2.4/) and [Meta Debug Token endpoint](https://developers.facebook.com/docs/graph-api/reference/debug_token/), checked 2026-12-16 | 7 | Use the native SDK and verify access-token app identity and user identity server-side | Implemented; provider setup/device validation pending | Android SDK returns only a provider access token. Ktor uses Meta's documented debug-token response to check validity, app ID, expiry and user ID; the extra profile request is unnecessary for this check. The app secret is server-only. The lab requests only `public_profile`; no email is requested, trusted, or used to identify/link the account. Deterministic tests cover app mismatch and expiry. | 2026-12-16 |
| External OIDC authorization | [AppAuth Android](https://github.com/openid/AppAuth-Android), checked 2026-12-16 | 7 | Use external browser authorization code with PKCE, state and nonce; keep the API out of authorization-server role | Implemented; issuer setup/device validation pending | AppAuth performs OIDC discovery, browser flow, PKCE and token exchange. The Ktor API validates RS256/ES256 ID token signatures, issuer, audience, expiry, and one-use provider-bound nonce before issuing its local lab session. Discovery and JWKS URLs require HTTPS hosts, and redirects are rejected. Deterministic tests cover claims, signature, nonce binding, insecure JWKS URLs and redirect rejection. No custom authorization endpoint or secret-bearing native client is used. | 2026-12-16 |
