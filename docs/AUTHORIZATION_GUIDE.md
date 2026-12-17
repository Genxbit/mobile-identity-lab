# Authorization flows at a glance

Short guide to the Android, iOS and Ktor flows. Each section shows the shared server exchange once, followed by small client examples. Snippets omit routine UI and error handling; types match the app repositories. Never log passwords, tokens, authorization codes, passkey assertions, or MFA/recovery codes.

## Email and password

Ktor hashes passwords with Argon2id and keeps accounts and sessions in memory. Registration starts with a restricted session until email verification. Email delivery is simulated: a development code is shown in the app and does not prove mailbox access.

**Setup:** Run the backend with `APP_ENV=development` to receive the test code. For a device, use the HTTPS setup in the [README](../README.md#run-locally).

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    A->>S: POST /api/v1/auth/register (email, password)
    S->>S: Hash password and create restricted session
    S-->>A: SessionResponse + development code
    A->>S: POST /api/v1/auth/email/verify (code, bearer token)
    S-->>A: OperationResponse and verified account
```

### Android

```kotlin
val created: SessionResponse = authenticationRepository.register(
    CredentialsRequest(email, password)
)
val verified: OperationResponse = accountRepository.verifyEmail(
    EmailVerificationRequest(created.demoCode)
)
val session: SessionResponse = authenticationRepository.login(
    CredentialsRequest(email, password)
)
```

### iOS

```swift
let created: SessionResponse = try await auth.register(email: email, password: password)
guard let token = created.accessToken else { throw APIError.invalidResponse }
let code = try await auth.verify(token: token, code: nil) // development-only code
_ = try await auth.verify(token: token, code: code)
let session: SessionResponse = try await auth.login(email: email, password: password)
```

## Sessions and token storage

Refresh returns a new access token and, when rotation is enabled, a new refresh token. Clients replace the pair together. Server sessions are in memory and disappear when Ktor restarts.

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    A->>S: POST /api/v1/session/refresh (refresh token)
    S->>S: Validate and rotate refresh token
    S-->>A: SessionResponse with new token pair
    A->>A: Replace locally stored token pair
```

### Android

```kotlin
val refresh = checkNotNull(tokenStorage.refreshToken())
val response: SessionResponse = sessionRepository.refreshSession(
    RefreshSessionRequest(refreshToken = refresh)
)
sessionManager.acceptSession(response, tokenStorage.selectedMode())
```

Storage choices are memory, plain Preferences DataStore, or AES-GCM DataStore encryption with an Android Keystore key. Keystore protects stored bytes, not a compromised running app.

```kotlin
val cipher = Cipher.getInstance("AES/GCM/NoPadding")
cipher.init(Cipher.ENCRYPT_MODE, key()) // key() reads/creates an Android Keystore key
val encrypted = cipher.doFinal(tokenPair.toByteArray(Charsets.UTF_8))
```

See [AndroidTokenStorage.kt](../android/app/src/main/java/dev/mobileidentitylab/data/session/AndroidTokenStorage.kt) for IV handling and persistence.

### iOS

```swift
let state: SessionState = try await session.refresh(rotate: rotateRefreshToken)
let tokens: Tokens = try session.tokens()
```

The session use case stores the refreshed pair through `KeychainStore`. Keychain items are scoped to the HTTPS backend and use `kSecAttrAccessibleWhenUnlockedThisDeviceOnly`; iOS does not add a separate AES layer.

```swift
let store = KeychainStore(backend: backend)
try store.write(tokens) // Security framework Keychain item
```

See [KeychainStore.swift](../ios/MobileIdentityLab/Data/Storage/KeychainStore.swift). Logout clears the local pair and requests server revocation.

## Passkeys

Both clients use the same WebAuthn options and verification endpoints. The platform API creates or returns a credential; Ktor and Yubico verify the challenge, origin, RP ID, and signature. Registration requires a verified signed-in account; authentication can discover a passkey.

### Android passkey authentication

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    participant C as Credential Manager
    A->>S: POST /api/v1/passkeys/authentication/options
    S-->>A: PasskeyOptionsResponse
    A->>C: GetCredentialRequest with server options
    C-->>A: WebAuthn assertion
    A->>S: POST /api/v1/passkeys/authentication/verify (ceremony ID, assertion)
    S->>S: Verify WebAuthn response
    S-->>A: SessionResponse
```

### iOS passkey authentication

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    participant P as AuthenticationServices
    A->>S: POST /api/v1/passkeys/authentication/options
    S-->>A: PasskeyOptionsResponse
    A->>P: Start platform passkey assertion request
    P-->>A: WebAuthn assertion
    A->>S: POST /api/v1/passkeys/authentication/verify (ceremony ID, assertion)
    S->>S: Verify WebAuthn response
    S-->>A: SessionResponse
```

**Setup:** Both platforms require a public HTTPS RP domain and platform association. Android needs `/.well-known/assetlinks.json`, the package/signing fingerprint and matching Android origin. iOS needs `/.well-known/apple-app-site-association`, Associated Domains and the matching iOS origin. The local API may still use Caddy. Follow the [passkey setup](../README.md#passkey-sign-in-public-domain-required). Caddy does not replace public domain association.

### Android

```kotlin
val options = authenticationRepository.getPasskeyAuthenticationOptions()
val assertion = passkeyAuthenticator.get(activity, options.optionsJson) // Credential Manager
val session: SessionResponse = authenticationRepository.verifyPasskeyAuthentication(
    PasskeyVerificationRequest(options.ceremonyId, assertion)
)

val registration = authenticationRepository.getPasskeyRegistrationOptions()
val attestation = passkeyAuthenticator.create(activity, registration.optionsJson)
val registered: OperationResponse = authenticationRepository.verifyPasskeyRegistration(
    PasskeyVerificationRequest(registration.ceremonyId, attestation)
)
```

The use cases pass server options to Credential Manager and submit its response plus the ceremony ID to Ktor.

### iOS

```swift
let response: SessionResponse = try await passkeys.authenticate()
try await passkeys.register(token: session.tokens().access)
```

The adapter uses AuthenticationServices. The view model handles an MFA challenge in the authentication response before storing tokens. Public associations and live device ceremonies remain unverified.

## Google Sign-In

Ktor issues a one-use nonce. Each platform's Google client requests an ID token bound to it; Ktor validates the token and nonce before issuing a lab session.

### Android Google Sign-In

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    participant C as Credential Manager
    A->>S: POST /api/v1/providers/google/nonce
    S-->>A: NonceResponse
    A->>C: GetGoogleIdOption with nonce
    C-->>A: Google ID token
    A->>S: POST /api/v1/providers/google/sign-in (idToken)
    S->>S: Verify signature, audience, issuer and nonce
    S-->>A: SessionResponse
```

### iOS Google Sign-In

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    participant G as Google Sign-In SDK
    A->>S: POST /api/v1/providers/google/nonce
    S-->>A: NonceResponse
    A->>G: Sign-in request with nonce
    G-->>A: Google ID token
    A->>S: POST /api/v1/providers/google/sign-in (idToken)
    S->>S: Verify signature, audience, issuer and nonce
    S-->>A: SessionResponse
```

**Setup:** Create Android, iOS and Web OAuth clients in the same Google project. Ktor’s accepted audience must match the Web client ID. Use the Android debug signing fingerprint and iOS bundle ID `dev.mobileidentitylab.ios` on their respective clients. See [Google setup](../README.md#google-sign-in).

### Android

```kotlin
val nonce = checkNotNull(authenticationRepository.createGoogleNonce().nonce)
val idToken = googleCredentialProvider.getIdToken(activity, nonce)
val session: SessionResponse = authenticationRepository.signInWithGoogle(
    GoogleSignInRequest(idToken)
)
```

The use case passes the nonce into `GetGoogleIdOption` and posts the returned ID token to `POST /api/v1/providers/google/sign-in`.

### iOS

```swift
// FederatedSignInUseCase requests the nonce and invokes GoogleSignIn.
let session: SessionResponse = try await federatedSignIn.signInWithGoogle()
```

The iOS setup needs the iOS client ID, Web/server client ID and reversed iOS client ID in ignored `ios/Signing.local.xcconfig`.

## Facebook Login

The native Meta SDK returns an access token; Ktor checks it against the configured Meta app. The lab requests only `public_profile`, not Facebook email.

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant M as Meta Login SDK
    participant S as Ktor
    A->>M: Start native Facebook Login
    M-->>A: Access token
    A->>S: POST /api/v1/providers/facebook/sign-in (accessToken)
    S->>M: Validate token and app identity
    S-->>A: SessionResponse
```

**Setup:** Configure the Android package/signing key and iOS bundle ID in your Meta app. Put the client token in local client config; keep the Meta app secret on the server only. See [Facebook setup](../README.md#facebook-login).

### Android

```kotlin
val accessToken = facebookCredentialProvider.getAccessToken(activity)
val session: SessionResponse = authenticationRepository.signInWithFacebook(
    FacebookSignInRequest(accessToken)
)
```

The use case obtains an access token from the Meta Login SDK and sends it to the typed Ktor endpoint.

### iOS

```swift
let session: SessionResponse = try await federatedSignIn.signInWithFacebook()
```

The iOS app requests only `public_profile`. If Meta returns a Limited Login authentication token instead of an access token, the app reports it as unsupported; it does not send it to Ktor or fall back to a stub.

## External OIDC with PKCE

The external issuer handles user authorization. AppAuth performs discovery, system-browser authorization, state validation, PKCE S256 and code exchange. The client sends the resulting ID token to Ktor. Ktor is the relying party; it is not an authorization server.

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    participant B as System browser
    participant I as OIDC issuer
    A->>S: POST /api/v1/providers/oidc/nonce
    S-->>A: NonceResponse
    A->>B: Authorization request (nonce, state, PKCE challenge)
    B->>I: User authorizes
    I-->>B: Authorization code
    B-->>A: Redirect (code, state)
    A->>I: Token request (code, PKCE verifier)
    I-->>A: ID token
    A->>S: POST /api/v1/providers/oidc/sign-in (idToken)
    S->>S: Verify issuer, audience, signature and nonce
    S-->>A: SessionResponse
```

**Setup:** Register a public native client with the external issuer and use the exact platform redirect URI. Android uses `dev.mobileidentitylab:/oauth2redirect`; iOS uses `dev.mobileidentitylab.ios:/oauth2redirect`. Configure the matching issuer and client ID for Ktor. See [OIDC setup](../README.md#external-oidc-with-pkce).

### Android

```kotlin
val nonce = checkNotNull(authenticationRepository.createOidcNonce().nonce)
oidcLauncher.launch(
    Intent(context, OidcAuthorizationActivity::class.java)
        .putExtra(OidcAuthorizationActivity.EXTRA_NONCE, nonce)
)
// In the activity-result callback, after AppAuth returns an ID token:
val session: SessionResponse = authenticationRepository.signInWithOidc(
    OidcSignInRequest(idToken)
)
```

### iOS

```swift
// FederatedSignInUseCase runs discovery, AppAuth browser/PKCE, then token exchange.
let session: SessionResponse = try await federatedSignIn.signInWithOIDC()
```

No client secret belongs in either native app. Missing provider configuration disables the option; sign-in never silently uses a simulated response.

## MFA and account recovery

When MFA is required, primary sign-in returns a challenge without session tokens. The app asks the user’s authenticator for a TOTP code; Ktor issues tokens only after verification. Enrollment is confirmed with a code from the authenticator app.

### MFA enrollment

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    participant T as Authenticator app
    A->>S: POST /api/v1/mfa/enrollment
    S-->>A: Provisioning URI
    A->>T: Add account from URI
    T-->>A: Current TOTP code
    A->>S: POST /api/v1/mfa/enrollment/confirm
    S-->>A: MFA enabled
```

### MFA sign-in

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    participant T as Authenticator app
    A->>S: Primary sign-in request
    S-->>A: MFA challenge without tokens
    T-->>A: Current TOTP code
    A->>S: POST /api/v1/mfa/verify
    S->>S: Check code, expiry and replay
    S-->>A: Authenticated session
```

### Android

```kotlin
val firstStep: SessionResponse = authenticationRepository.login(
    CredentialsRequest(email, password)
)
val session = if (firstStep.requiresMfa) {
    accountRepository.verifyMfa(
        MfaVerificationRequest(checkNotNull(firstStep.challengeId), challengeCode)
    )
} else firstStep
sessionManager.acceptSession(session, tokenStorage.selectedMode())
val setup: MfaSetupResponse = accountRepository.enrollMfa()
val enabled: OperationResponse = accountRepository.confirmMfaEnrollment(
    MfaEnrollmentConfirmationRequest(enrollmentCode)
)
```

The enrollment response contains the one-time setup URI; confirm it with a current code from the authenticator app.

### iOS

```swift
let completed: SessionResponse = try await mfa.verify(
    challengeId: challengeId,
    code: challengeCode
)
try session.accept(completed)
let setup: OperationResponse = try await mfa.enroll(token: session.tokens().access)
let enabled: OperationResponse = try await mfa.confirm(
    code: enrollmentCode,
    token: session.tokens().access
)
```

The enrollment response contains a one-time provisioning URI. Keep it and the authenticator codes private.

### Password recovery

Recovery codes are shown only in local development and do not prove mailbox access. Successful recovery changes the local test password and revokes sessions.

```mermaid
sequenceDiagram
    participant A as Mobile app
    participant S as Ktor
    A->>S: POST /api/v1/account-recovery (email)
    S-->>A: OperationResponse (development code only locally)
    A->>S: POST /api/v1/account-recovery/complete (email, code, new password)
    S->>S: Replace password hash and revoke sessions
    S-->>A: OperationResponse
```

#### Android

```kotlin
val started: OperationResponse = accountRepository.startAccountRecovery(EmailRequest(email))
val completed: OperationResponse = accountRepository.completeAccountRecovery(
    RecoveryCompletionRequest(email, checkNotNull(started.demoCode), newPassword)
)
```

#### iOS

```swift
let started: OperationResponse = try await accounts.startRecovery(email)
let completed: OperationResponse = try await accounts.completeRecovery(
    email: email, code: recoveryCode, password: newPassword
)
```

## Simulated identity features

Email change and age assurance are API demonstrations only. Email change does not update the account identity; age assurance does not verify age or affect access. See the [feature matrix](FEATURE_MATRIX.md) for status and limitations.

The platform-independent endpoint definitions are in [OpenAPI](api/openapi.yaml); setup instructions are grouped by enabler in the [README](../README.md#optional-sign-in-setup).
