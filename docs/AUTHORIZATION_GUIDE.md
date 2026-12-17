# Authorization flows at a glance

Compact guide to implemented mobile/Ktor flows. Snippets show the request and response; routine error handling is omitted. Never log passwords or tokens.

## Phase 4 — Email and password

Ktor hashes passwords with Argon2id and creates a local session. Email verification is simulated; its code does not prove mailbox access.

**Setup:** Run Ktor. For a Pixel, use the Caddy HTTPS setup. Set `APP_ENV=development` to receive the simulated verification code.

```mermaid
sequenceDiagram
    participant A as Android app
    participant S as Ktor server
    A->>S: POST /api/v1/auth/register (email, password)
    S->>S: Hash password and create account/session
    S-->>A: Session + simulated verification code
    A->>S: POST /api/v1/auth/email/verify (code)
    S-->>A: Account marked verified
```

The repository returns a session response; in development it also carries the simulated verification code. Verification returns an operation response:

```kotlin
val created: SessionResponse = authenticationRepository.register(CredentialsRequest(email, password))
val verified: OperationResponse = authenticationRepository.verifyEmail(EmailVerificationRequest(created.demoCode))
```

Login uses `POST /api/v1/auth/login` and returns session state and tokens after checking the password hash. This is a local learning service, not production identity infrastructure.

```kotlin
val session: SessionResponse = authenticationRepository.login(CredentialsRequest(email, password))
```

## Phase 5 — Session tokens (after sign-in)

This phase adds session storage and refresh, not a sign-in method. Refresh rotates the refresh token; the old one is rejected.

**Setup:** No provider account or manual Keystore setup. Choose a storage mode and sign in. For encrypted DataStore, the app creates an AES key in Android Keystore and stores AES-GCM ciphertext. Server sessions disappear when Ktor restarts.

```mermaid
sequenceDiagram
    participant A as Android app
    participant S as Ktor server
    A->>S: POST /api/v1/session/refresh (refresh token)
    S->>S: Validate and rotate refresh token
    S-->>A: New access and refresh tokens
    A->>A: Replace locally stored tokens
```

```kotlin
val rotated: SessionResponse = sessionRepository.refreshSession(
    RefreshSessionRequest(refreshToken = currentRefreshToken)
)
tokenStorage.save(rotated.accessToken, rotated.refreshToken, storageMode)
```

The three modes are in-memory, plain DataStore, and Keystore-encrypted DataStore. Keystore protects stored bytes, not a compromised running app.

In encrypted mode, `key()` reads or creates a non-exportable AES key in Android Keystore. AES-GCM encrypts the token pair; DataStore receives the IV and ciphertext, never the key or plaintext tokens:

```kotlin
val cipher = Cipher.getInstance("AES/GCM/NoPadding")
cipher.init(Cipher.ENCRYPT_MODE, key()) // key() uses AndroidKeyStore
val encrypted = cipher.doFinal(tokenPair.toByteArray(Charsets.UTF_8))
val stored = ByteBuffer.allocate(4 + cipher.iv.size + encrypted.size)
    .putInt(cipher.iv.size).put(cipher.iv).put(encrypted).array()
preferences[TOKEN_PAIR] = Base64.encodeToString(stored, Base64.NO_WRAP)
```

The app needs the IV to decrypt later. See [AndroidTokenStorage.kt](../android/app/src/main/java/dev/mobileidentitylab/data/session/AndroidTokenStorage.kt) for the complete implementation.

## Phase 6 — Passkeys

Register a passkey for a verified signed-in account; authentication can discover it. Ktor verifies the WebAuthn response.

**Setup:** A public HTTPS RP domain must serve `/.well-known/assetlinks.json` for package `dev.mobileidentitylab` and the installed signing certificate. Configure matching RP ID and Android origin in the app/server, and use a provider that accepts the app build. Caddy does not replace this association. See [Android prerequisites](https://developer.android.com/identity/credential-manager/prerequisites) and [passkey setup](../README.md#live-passkey-setup).

```mermaid
sequenceDiagram
    participant A as Android app
    participant S as Ktor server
    participant C as Credential Manager
    A->>S: POST /api/v1/passkeys/authentication/options
    S-->>A: WebAuthn challenge and options
    A->>C: Request a passkey
    C-->>A: WebAuthn assertion
    A->>S: POST /api/v1/passkeys/authentication/verify (assertion)
    S->>S: Verify challenge, origin, RP and signature
    S-->>A: Lab session
```

The client requests options, passes them to Credential Manager, then sends its assertion to Ktor. The response is a `SessionResponse`:

```kotlin
val options = repository.getPasskeyAuthenticationOptions()
val credential = CredentialManager.create(activity).getCredential(
    activity, GetCredentialRequest(listOf(GetPublicKeyCredentialOption(options.optionsJson)))
).credential as? PublicKeyCredential ?: error("No passkey assertion returned")
val session: SessionResponse = repository.verifyPasskeyAuthentication(
    PasskeyVerificationRequest(options.ceremonyId, credential.authenticationResponseJson)
)
```

For registration, the client requests registration options, then sends Credential Manager's response to Ktor and receives an operation response:

```kotlin
val options = repository.getPasskeyRegistrationOptions()
val result = CredentialManager.create(activity).createCredential(
    activity, CreatePublicKeyCredentialRequest(options.optionsJson)
) as CreatePublicKeyCredentialResponse
val registered: OperationResponse = repository.verifyPasskeyRegistration(
    PasskeyVerificationRequest(options.ceremonyId, result.registrationResponseJson)
)
```

Implementation is complete; live device setup remains outstanding.

### iOS native passkeys

The SwiftUI app uses AuthenticationServices to create a platform passkey for a verified signed-in account or request a discoverable assertion. It sends the WebAuthn response to Ktor; Yubico verifies it and returns a session after sign-in.

**Setup:** Use the same public RP domain as Android. Host `/.well-known/apple-app-site-association` with the signed app's application identifier, set `PASSKEY_RP_ID` in the ignored `ios/Signing.local.xcconfig`, and configure Ktor's matching `WEBAUTHN_RP_ID` and `WEBAUTHN_IOS_ORIGIN=https://<RP-domain>`. The API can remain local behind Caddy. See [iOS passkey setup](../README.md#ios).

```mermaid
sequenceDiagram
    participant A as iOS app
    participant S as Ktor server
    participant AS as AuthenticationServices
    A->>S: POST /api/v1/passkeys/authentication/options
    S-->>A: WebAuthn challenge and options
    A->>AS: Request discoverable passkey
    AS-->>A: WebAuthn assertion
    A->>S: POST /api/v1/passkeys/authentication/verify (assertion)
    S->>S: Verify challenge, origin, RP and signature
    S-->>A: SessionResponse
```

The client sends the server options to AuthenticationServices, then posts its credential response and ceremony ID. Ktor returns a session response:

```swift
let session = try await passkeyUseCase.authenticate()
try sessionUseCase.accept(session)
```

Registration follows the same options → native request → verification sequence and requires an authenticated, verified account. The platform adapter has no simulated fallback. A public app association and live iPhone ceremony remain unverified.

## Phase 7 — Federated sign-in

### Google

Ktor issues a one-use nonce. Credential Manager returns a Google ID token bound to it; Ktor validates it before issuing a lab session.

**Setup:** Create a Google Auth Platform project and OAuth clients. Set the web/server client ID as `googleServerClientId` in local Gradle properties and `GOOGLE_OIDC_CLIENT_ID` for Ktor. Configure the Android package/signing identity and test-user consent settings. See [Google setup](https://developer.android.com/identity/sign-in/credential-manager-siwg).

```mermaid
sequenceDiagram
    participant A as Android app
    participant S as Ktor server
    participant G as Google / Credential Manager
    A->>S: POST /api/v1/providers/google/nonce
    S-->>A: One-use nonce
    A->>G: Request Google ID token using nonce
    G-->>A: Google ID token
    A->>S: POST /api/v1/providers/google/sign-in (ID token)
    S->>G: Validate token and claims
    S-->>A: Lab session
```

The client first obtains the nonce from Ktor, then asks Credential Manager for a Google ID token. The production adapter also checks configuration and the returned credential type; this short excerpt omits that handling:

```kotlin
val nonce = checkNotNull(repository.createGoogleNonce().nonce)
val option = GetGoogleIdOption.Builder()
    .setServerClientId(BuildConfig.GOOGLE_SERVER_CLIENT_ID).setNonce(nonce)
    .setFilterByAuthorizedAccounts(false).build()
val credential = CredentialManager.create(activity).getCredential(
    activity, GetCredentialRequest.Builder().addCredentialOption(option).build()
).credential as? CustomCredential ?: error("No Google credential returned")
check(credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
val session: SessionResponse = repository.signInWithGoogle(GoogleSignInRequest(idToken))
```

### Facebook

Meta SDK requests `public_profile`; Ktor checks the access token against the configured Meta app. Facebook email is not requested.

**Setup:** Create a Meta developer app with Facebook Login for Android. Set package `dev.mobileidentitylab`, activity `dev.mobileidentitylab.MainActivity`, and debug key hash. Put App ID/client token in local Gradle properties; App ID/secret/Graph API version in the server environment. Keep development mode on and add a tester. Keep the app secret server-side. See [Meta Android setup](https://developers.facebook.com/docs/facebook-login/android/) and [development roles](https://developers.facebook.com/docs/apps/managing-development-cycle).

```mermaid
sequenceDiagram
    participant A as Android app
    participant M as Meta SDK
    participant S as Ktor server
    A->>M: Start Facebook Login
    M-->>A: Facebook access token
    A->>S: POST /api/v1/providers/facebook/sign-in (access token)
    S->>M: Check token and app identity
    S-->>A: Lab session
```

The provider adapter receives an access token from the Meta SDK; the repository request returns the lab session:

```kotlin
val accessToken = facebookCredentialProvider.getAccessToken(activity)
val session: SessionResponse = repository.signInWithFacebook(FacebookSignInRequest(accessToken))
```

### External OIDC with PKCE

AppAuth uses the system browser and external OIDC issuer for discovery, state, PKCE, and code exchange. Ktor validates the ID token and issues a lab session; it is not an authorization server.

**Setup:** Register a public native client at an OIDC issuer with Authorization Code + PKCE and redirect `dev.mobileidentitylab:/oauth2redirect`. Set issuer/client ID/redirect URI in local Gradle properties and matching issuer/client ID for Ktor.

```mermaid
sequenceDiagram
    participant A as Android app
    participant B as System browser
    participant I as OIDC issuer
    participant S as Ktor API
    A->>S: POST /api/v1/providers/oidc/nonce
    S-->>A: One-use nonce
    A->>B: Authorization request + PKCE challenge + state
    B->>I: User authorizes
    I-->>B: Authorization code
    B-->>A: Redirect with code and state
    A->>I: Exchange code + PKCE verifier
    I-->>A: ID token
    A->>S: POST /api/v1/providers/oidc/sign-in (ID token)
    S->>S: Validate issuer, audience, signature, nonce
    S-->>A: Lab session
```

After AppAuth completes the browser and token exchange, the client sends the returned ID token to Ktor and receives a session response:

```kotlin
val idToken = appAuthResult.idToken // Result from the AppAuth callback
val session: SessionResponse = authenticationRepository.signInWithOidc(OidcSignInRequest(idToken))
```

Configure provider apps yourself; live sign-in is unverified. Missing configuration fails closed, with no stub fallback.

## Phase 8 — Authenticator MFA and recovery

MFA is a second step. If required, primary sign-in returns a challenge without tokens. Ktor issues the session only after a valid TOTP code.

**Setup:** No provider account needed. Sign in, enroll, and scan the QR code with a TOTP authenticator app. MFA/recovery state is in memory. Set `APP_ENV=development` to receive the simulated recovery code.

```mermaid
sequenceDiagram
    participant A as Android app
    participant S as Ktor server
    participant T as Authenticator app
    A->>S: Sign in with primary method
    S-->>A: MFA challenge (no session tokens)
    T-->>A: Current TOTP code
    A->>S: POST /api/v1/mfa/verify (challenge ID, code)
    S->>S: Verify code, expiry and replay status
    S-->>A: Session tokens
```

```kotlin
val firstStep: SessionResponse = authenticationRepository.login(CredentialsRequest(email, password))
val session = if (firstStep.requiresMfa) {
    accountRepository.verifyMfa(
        MfaVerificationRequest(checkNotNull(firstStep.challengeId), code)
    )
} else firstStep
```

Enrollment requires a signed-in session and code confirmation. Recovery uses a one-time code to replace the password and revoke sessions; delivery is simulated and does not prove mailbox access.

```kotlin
val started: OperationResponse = accountRepository.startAccountRecovery(EmailRequest(email))
val completed: OperationResponse = accountRepository.completeAccountRecovery(
    RecoveryCompletionRequest(email, checkNotNull(started.demoCode), newPassword)
)
```

## Phase 9 — Age-assurance scenario

**Setup:** None; no provider is selected. The scenario is only acknowledged and does not verify age or change access. Email change is also simulated.

```kotlin
val result: OperationResponse = accountRepository.simulateAgeAssuranceScenario(
    AgeAssuranceScenarioRequest("adult")
)
```

The API contract is in [OpenAPI](api/openapi.yaml); current implementation status and prerequisites are in the [feature matrix](FEATURE_MATRIX.md).
