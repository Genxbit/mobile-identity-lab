import Foundation
import Observation

@MainActor @Observable
final class IdentityViewModel {
    enum Action: Equatable { case changeEmail, confirmEmail, restore, register, login, verify, code, profile, refresh, logout, recovery, mfa, lab, passkeyRegistration, passkeyAuthentication, googleSignIn, facebookSignIn, oidcSignIn }
    enum RefreshStrategy: String, CaseIterable { case manual = "Manual", reactive = "Reactive", proactive = "Proactive" }

    let auth: AuthenticationRepository
    let passkeys: PasskeyUseCase
    let federatedSignIn: FederatedSignInUseCase
    let session: SessionUseCase
    let profiles: ProfileRepository
    let accounts: AccountRepository
    let mfa: MFARepository
    let developerTools: DeveloperToolsRepository
    let tokenStore: SwitchingTokenStore?
    var state = SessionState.signedOut
    var demoCode: String?
    var profile: Profile?
    var accountEmail: String?
    let passkeyConfigured: Bool
    let googleConfigured: Bool
    let facebookConfigured: Bool
    let oidcConfigured: Bool
    var busy: Action?
    var errorMessage: String?
    var emailScreen = false
    var methodChooserPresented = false
    var restored = false
    var refreshedAt: Date?
    enum SessionNotice { case expired, revoked }
    var sessionNotice: SessionNotice?
    var mfaChallengeId: String?
    private(set) var mfaEnabled = false
    private(set) var mfaSetup: AuthenticatorSetup?
    var capabilities: [String: String] = [:]
    var labControlsAvailable = false
    var eventLog: [String] = []
    var rotateRefreshToken = true
    var refreshStrategy: RefreshStrategy = .manual
    private var proactiveTask: Task<Void, Never>?
    private var active = false

    init(client: IdentityClient, store: any TokenStore, passkeyRPID: String = "passkeys.example.test",
         passkeyAuthenticator: (any PasskeyAuthenticator)? = nil,
         providerConfiguration: IdentityProviderConfiguration = IdentityProviderConfiguration(),
         federatedAuthenticator: (any FederatedAuthenticator)? = nil) {
        let authentication = AuthenticationRepository(client: client)
        auth = authentication
        passkeys = PasskeyUseCase(
            repository: authentication,
            authenticator: passkeyAuthenticator ?? AuthenticationServicesPasskeyAuthenticator(relyingPartyID: passkeyRPID)
        )
        let providerAuthenticator = federatedAuthenticator ?? NativeFederatedAuthenticator(configuration: providerConfiguration)
        federatedSignIn = FederatedSignInUseCase(repository: authentication, authenticator: providerAuthenticator)
        passkeyConfigured = !passkeyRPID.isEmpty && passkeyRPID != "passkeys.example.test"
        googleConfigured = providerConfiguration.googleEnabled
        facebookConfigured = providerConfiguration.facebookEnabled
        oidcConfigured = providerConfiguration.oidcEnabled
        session = SessionUseCase(repository: SessionRepository(client: client), store: store)
        profiles = ProfileRepository(client: client)
        accounts = AccountRepository(client: client)
        mfa = MFARepository(client: client)
        developerTools = DeveloperToolsRepository(client: client)
        tokenStore = store as? SwitchingTokenStore
    }

    func restore() async {
        await perform(.restore) {
            try await restoreSession()
            restored = true
            record("Session restored")
            if state == .verification {
                demoCode = try await auth.verify(token: session.tokens().access, code: nil)
            }
        }
    }

    private func restoreSession() async throws {
        state = try await session.restore(rotate: rotateRefreshToken)
        syncAuthenticatorState()
        accountEmail = session.email
        if state == .signedOut { reset() }
        scheduleProactiveRefresh()
    }

    func startDemo() {
        guard restored, busy == nil, state == .signedOut, mfaChallengeId == nil else { return }
        methodChooserPresented = true
    }

    func cancelMfa() {
        guard busy == nil else { return }
        mfaChallengeId = nil
        accountEmail = nil
        startDemo()
    }

    private func finishSignIn(_ response: SessionResponse, email: String?) throws {
        state = try session.accept(response)
        mfaSetup = nil
        syncAuthenticatorState()
        sessionNotice = nil
        mfaChallengeId = nil
        accountEmail = response.email ?? email
        demoCode = response.demoCode
        emailScreen = false
        methodChooserPresented = false
        scheduleProactiveRefresh()
    }

    private func acceptSignIn(_ response: SessionResponse, email: String?) throws {
        if response.requiresMfa == true || response.sessionStatus == "mfa_pending" {
            guard !response.simulated, !response.authenticated,
                  let id = response.challengeId, !id.isEmpty else { throw APIError.invalidResponse }
            try clearSession()
            emailScreen = false
            methodChooserPresented = false
            accountEmail = email
            mfaChallengeId = id
            record("Authenticator challenge required")
            return
        }
        try finishSignIn(response, email: email)
    }

    func signIn(email: String, password: String, register: Bool) async {
        await perform(register ? .register : .login) {
            guard state == .signedOut else { return }
            mfaChallengeId = nil
            let address = email.trimmingCharacters(in: .whitespacesAndNewlines)
            let response = register
                ? try await auth.register(email: address, password: password)
                : try await auth.login(email: address, password: password)
            try acceptSignIn(response, email: address)
            record(register ? "Test account created" : "Email sign-in completed")
        }
    }

    func signInWithPasskey() async {
        await perform(.passkeyAuthentication) {
            guard state == .signedOut, passkeyConfigured else { throw PasskeyAuthenticatorError.invalidOptions }
            let response = try await passkeys.authenticate()
            try acceptSignIn(response, email: nil)
            record("Passkey sign-in completed")
        }
    }

    func signInWithGoogle() async { await signInWithProvider(.googleSignIn, name: "Google") { try await federatedSignIn.signInWithGoogle() } }
    func signInWithFacebook() async { await signInWithProvider(.facebookSignIn, name: "Facebook") { try await federatedSignIn.signInWithFacebook() } }
    func signInWithOIDC() async { await signInWithProvider(.oidcSignIn, name: "OIDC") { try await federatedSignIn.signInWithOIDC() } }

    private func signInWithProvider(_ action: Action, name: String, operation: () async throws -> SessionResponse) async {
        await perform(action) {
            guard state == .signedOut else { return }
            let response = try await operation()
            try acceptSignIn(response, email: nil)
            record("\(name) sign-in completed")
        }
    }

    func resumeProviderAuthorization(with url: URL) {
        federatedSignIn.resumeAuthorization(with: url)
    }

    func registerPasskey() async {
        await perform(.passkeyRegistration) {
            guard state == .signedIn, passkeyConfigured else { throw PasskeyAuthenticatorError.invalidOptions }
            try await passkeys.register(token: session.tokens().access)
            record("Passkey registered")
        }
    }

    func verify(_ code: String?) async {
        await perform(code == nil ? .code : .verify) {
            demoCode = try await auth.verify(token: session.tokens().access, code: code)
            if code != nil {
                try await restoreSession()
                record("Email verified")
            }
        }
    }

    func openProfile() async {
        await perform(.profile) {
            do {
                profile = try await profiles.profile(session.tokens().access)
            } catch APIError.http(401) where refreshStrategy == .reactive {
                try await refreshSession()
                profile = try await profiles.profile(session.tokens().access)
                record("Session refreshed after profile request")
            }
            record("Protected profile opened")
        }
    }

    private func refreshSession() async throws {
        state = try await session.refresh(rotate: rotateRefreshToken)
        syncAuthenticatorState()
        accountEmail = session.email ?? accountEmail
        refreshedAt = Date()
        scheduleProactiveRefresh()
        record(rotateRefreshToken ? "Session refreshed with rotation" : "Session refreshed without rotation")
    }

    func refresh() async {
        await perform(.refresh) { try await refreshSession() }
    }

    func logout() async {
        await perform(.logout) {
            let token = try session.tokens().access
            try clearSession()
            record("Local credentials cleared")
            do {
                try await session.repository.logout(token)
                record("Server session revoked")
            } catch is CancellationError {
                return
            } catch {
                errorMessage = String(localized: "Signed out on this device. The server could not confirm session revocation.")
            }
        }
    }

    func loadCapabilities() async {
        guard busy == nil else { return }
        do {
            let result = try await developerTools.capabilities()
            labControlsAvailable = true
            capabilities = result.capabilities ?? [:]
            record("Feature capabilities loaded")
        } catch {
            labControlsAvailable = false
        }
    }

    func expireSession() async {
        await perform(.lab) {
            _ = try await developerTools.expireSession(token: try session.tokens().access)
            try clearSession(.expired)
            record("Session expiration requested")
        }
    }

    func revokeSession() async {
        await perform(.lab) {
            _ = try await developerTools.revokeSession(token: try session.tokens().access)
            try clearSession(.revoked)
            record("Session revoked by development control")
        }
    }

    func resetLab() async {
        await perform(.lab) {
            _ = try await developerTools.reset()
            try clearSession()
            record("Lab state reset")
        }
    }

    private func syncAuthenticatorState() {
        mfaEnabled = state == .signedIn && session.mfaEnabled
        if state != .signedIn || mfaEnabled { mfaSetup = nil }
    }

    func enrollMfa(restart: Bool = false) async {
        guard state == .signedIn, !mfaEnabled, restart || mfaSetup == nil else { return }
        await perform(.mfa) {
            mfaSetup = nil
            let result = try await mfa.enroll(token: session.tokens().access)
            try Task.checkCancellation()
            mfaSetup = try AuthenticatorSetup(result)
            record("Authenticator setup started")
        }
    }

    func confirmMfa(_ code: String) async {
        guard state == .signedIn, mfaSetup != nil, AuthenticatorSetup.validCode(code) else { return }
        await perform(.mfa) {
            let result = try await mfa.confirm(code: code, token: session.tokens().access)
            guard !result.simulated, result.mfaEnabled == true else { throw APIError.invalidResponse }
            mfaSetup = nil
            mfaEnabled = true
            record("Authenticator MFA enabled")
        }
    }

    func verifyMfa(_ code: String) async {
        await perform(.mfa) {
            guard let mfaChallengeId else { throw APIError.invalidResponse }
            let response = try await mfa.verify(challengeId: mfaChallengeId, code: code)
            try finishSignIn(response, email: accountEmail)
            record("Authenticator challenge completed")
        }
    }

    func startRecovery(_ email: String) async -> String? {
        var code: String?
        await perform(.recovery) {
            code = try await accounts.startRecovery(email).demoCode
            record("Password recovery requested")
        }
        return code
    }

    func completeRecovery(email: String, code: String, password: String) async -> Bool {
        var submitted = false
        await perform(.recovery) {
            _ = try await accounts.completeRecovery(email: email, code: code, password: password)
            submitted = true
            record("Password recovery completion submitted")
            if mfaChallengeId != nil { reset() }
            if state != .signedOut { try await restoreSession() }
        }
        return submitted
    }

    func changeEmail(_ email: String) async -> String? {
        var code: String?
        await perform(.changeEmail) {
            let address = email.trimmingCharacters(in: .whitespacesAndNewlines)
            let result = try await accounts.requestEmailChange(address, token: session.tokens().access)
            guard !result.simulated, let demo = result.demoCode else { throw APIError.invalidResponse }
            code = demo
            record("Email change requested")
        }
        return code
    }

    func verifyEmailChange(_ code: String) async -> Bool {
        var confirmed = false
        await perform(.confirmEmail) {
            let result = try await accounts.verifyEmailChange(code, token: session.tokens().access)
            try session.confirmEmailChange(result)
            accountEmail = session.email
            profile = nil
            confirmed = true
            record("Email change confirmed")
        }
        return confirmed
    }

    func testAgeScenario(_ scenario: String) async {
        await perform(.lab) {
            _ = try await accounts.ageScenario(scenario)
            record("Age assurance scenario sent (simulated)")
        }
    }

    func clearLocalCredentials() async {
        await perform(.logout) {
            try clearSession()
            record("Local credentials cleared; server session unchanged")
        }
    }

    func storage(_ mode: SwitchingTokenStore.Mode) {
        tokenStore?.mode = mode
        record("Token storage changed")
    }

    func refreshTimer(isActive: Bool) {
        active = isActive
        scheduleProactiveRefresh()
    }

    private func scheduleProactiveRefresh() {
        proactiveTask?.cancel()
        proactiveTask = nil
        guard active, refreshStrategy == .proactive, state == .signedIn,
              let expiry = session.expiresAt else { return }
        let delay = max(1, expiry.timeIntervalSinceNow - 60)
        proactiveTask = Task { [weak self] in
            try? await Task.sleep(for: .seconds(delay))
            guard !Task.isCancelled, let self else { return }
            self.proactiveTask = nil
            if self.busy != nil {
                self.scheduleProactiveRefresh()
            } else {
                await self.refresh()
            }
        }
    }

    private func record(_ event: String) {
        eventLog.insert(event, at: 0)
        eventLog = Array(eventLog.prefix(30))
    }

    private func clearSession(_ notice: SessionNotice? = nil) throws {
        reset()
        sessionNotice = notice
        try session.store.write(nil)
    }

    private func reset() {
        emailScreen = false
        methodChooserPresented = false
        proactiveTask?.cancel()
        proactiveTask = nil
        state = .signedOut
        restored = true
        refreshedAt = nil
        profile = nil
        accountEmail = nil
        demoCode = nil
        mfaChallengeId = nil
        mfaSetup = nil
        mfaEnabled = false
        sessionNotice = nil
    }

    private func perform(_ action: Action, operation: () async throws -> Void) async {
        guard busy == nil else { return }
        busy = action
        defer { busy = nil }
        do {
            try await operation()
        } catch is CancellationError {
            return
        } catch APIError.mfa {
            reset()
            errorMessage = String(localized: "Sign in again to start a new authenticator check.")
        } catch APIError.expired {
            reset()
            sessionNotice = .expired
        } catch APIError.storage {
            errorMessage = String(localized: "Couldn’t access Keychain. Unlock your device and try again.")
        } catch APIError.http(409) {
            errorMessage = String(localized: "This account already exists. Sign in if verified, or try a new test address.")
        } catch APIError.http(401) {
            switch action {
            case .login: errorMessage = String(localized: "Check your email and password and make sure the account is verified.")
            case .passkeyAuthentication: errorMessage = String(localized: "Passkey sign-in could not be verified. Try again or choose another sign-in method.")
            case .passkeyRegistration: errorMessage = String(localized: "Your session expired. Sign in again before adding a passkey.")
            case .googleSignIn, .facebookSignIn, .oidcSignIn: errorMessage = String(localized: "The provider could not verify sign-in. Check its setup and try again.")
            case .mfa where mfaChallengeId != nil:
                errorMessage = String(localized: "Check the authenticator code. If the challenge expired, cancel and sign in again.")
            default: errorMessage = String(localized: "Refresh your session and try again.")
            }
        } catch APIError.http(400) {
            switch action {
            case .mfa where mfaSetup != nil:
                errorMessage = String(localized: "Check the code. If setup expired, get a new setup key.")
            case .changeEmail: errorMessage = String(localized: "Enter a valid email address.")
            case .confirmEmail: errorMessage = String(localized: "Check the code or request a new email change.")
            case .register: errorMessage = String(localized: "Check the email address and use a password of 15–128 characters.")
            case .passkeyAuthentication, .passkeyRegistration:
                errorMessage = String(localized: "Passkey request expired or could not be verified. Start again.")
            default: errorMessage = String(localized: "Check the code. If it expired, sign out and create a new test account.")
            }
        } catch APIError.http(503) where [.googleSignIn, .facebookSignIn, .oidcSignIn].contains(action) {
            errorMessage = String(localized: "Provider setup is incomplete or temporarily unavailable. Check the app and server configuration.")
        } catch FederatedAuthenticatorError.unsupportedFacebookToken {
            errorMessage = String(localized: "Facebook returned a Limited Login token that this lab server does not support yet. Choose another sign-in method.")
        } catch FederatedAuthenticatorError.notConfigured {
            errorMessage = String(localized: "This sign-in method is not configured. Check the local provider setup.")
        } catch is FederatedAuthenticatorError {
            errorMessage = String(localized: "The provider could not complete sign-in. Try again or choose another method.")
        } catch is PasskeyAuthenticatorError {
            errorMessage = String(localized: "Passkey setup is incomplete. Check the RP domain and its app association.")
        } catch is URLError {
            errorMessage = String(localized: "Check the backend address, server and HTTPS certificate.")
        } catch {
            errorMessage = String(localized: "The server couldn’t complete the request. Please try again.")
        }
    }
}

struct AuthenticatorSetup {
    let key: String
    let qrPayload: String?

    init(_ response: OperationResponse) throws {
        guard !response.simulated, let secret = response.secret, !secret.isEmpty,
              secret.utf8.allSatisfy({ (65...90).contains($0) || (50...55).contains($0) }) else {
            throw APIError.invalidResponse
        }
        key = secret
        if let uri = response.provisioningUri, let parts = URLComponents(string: uri),
           parts.scheme == "otpauth", parts.host == "totp", !parts.path.isEmpty,
           parts.queryItems?.filter({ $0.name == "secret" }).map(\.value) == [secret] {
            qrPayload = uri
        } else {
            qrPayload = nil
        }
    }

    static func validCode(_ code: String) -> Bool {
        code.utf8.count == 6 && code.utf8.allSatisfy { (48...57).contains($0) }
    }
}
