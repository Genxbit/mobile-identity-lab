import Foundation
import Testing
@testable import MobileIdentityLab

@MainActor private final class MemoryStore: TokenStore {
    var pair: Tokens?
    func read() -> Tokens? { pair }
    func write(_ tokens: Tokens?) { pair = tokens }
}

@MainActor private final class RequestCounter { var count = 0 }

@MainActor
struct IdentityClientTests {
    private let store = MemoryStore()
    private let client = IdentityClient(backend: Backend("https://example.test")!)
    private var sessions: SessionUseCase {
        SessionUseCase(repository: SessionRepository(client: client), store: store)
    }

    @Test func validateBackend() {
        #expect(Backend("https://EXAMPLE.test:443/") == client.backend)
        for address in ["http://localhost", "https://user@host", "https://host/path", "https://host?q=1", "https://"] {
            #expect(Backend(address) == nil)
        }
    }

    @Test func separateKeychainEntries() throws {
        let host = UUID().uuidString
        let first = KeychainStore(backend: Backend("https://\(host).test")!)
        let second = KeychainStore(backend: Backend("https://\(host).test:8443")!)
        defer { try? first.write(nil) }
        try first.write(Tokens(access: "a", refresh: "b"))
        #expect(try second.read() == nil)
        try first.write(Tokens(access: "c", refresh: "d"))
        #expect(try first.read() == Tokens(access: "c", refresh: "d"))
        try first.write(nil)
        #expect(try first.read() == nil)
    }

    @Test func verificationAndRestore() throws {
        let pending = SessionResponse(simulated: false, authenticated: false, sessionStatus: "email_verification_required",
                                      requiresMfa: false, accessToken: "a", refreshToken: "b", demoCode: nil,
                                      challengeId: nil, mfaEnabled: false, expiresInSeconds: nil)
        #expect(try sessions.accept(pending) == .verification)
        let active = SessionResponse(simulated: false, authenticated: true, sessionStatus: "authenticated",
                                     requiresMfa: false, accessToken: nil, refreshToken: nil, demoCode: nil,
                                     challengeId: nil, mfaEnabled: false, expiresInSeconds: nil)
        #expect(try sessions.accept(active, restoring: true) == .signedIn)
        #expect(store.read() == Tokens(access: "a", refresh: "b"))
        #expect(throws: APIError.self) { try sessions.accept(active) }
    }

    @Test func mfaLocksProfile() throws {
        store.write(Tokens(access: "old", refresh: "old"))
        let challenge = SessionResponse(simulated: false, authenticated: false, sessionStatus: "mfa_pending",
                                        requiresMfa: true, accessToken: nil, refreshToken: nil, demoCode: nil,
                                        challengeId: "challenge", mfaEnabled: true, expiresInSeconds: nil)
        do {
            _ = try sessions.accept(challenge)
            Issue.record("MFA issued a session")
        } catch APIError.mfa {}
        #expect(store.read() == nil)
    }

    @Test func offlineRestorePreservesTokens() async {
        let pair = Tokens(access: "a", refresh: "b")
        store.write(pair)
        let offline = IdentityClient(backend: client.backend) { request in
            #expect(request.url?.path == "/api/v1/session")
            throw URLError(.notConnectedToInternet)
        }
        let model = IdentityViewModel(client: offline, store: store)
        await model.restore()
        #expect(store.read() == pair)
        #expect(model.errorMessage != nil)
    }

    @Test func offlineLogoutClearsSession() async {
        store.write(Tokens(access: "a", refresh: "b"))
        let offline = IdentityClient(backend: client.backend) { _ in throw URLError(.timedOut) }
        let model = IdentityViewModel(client: offline, store: store)
        model.state = .signedIn
        model.profile = Profile(displayName: "Test", email: nil)
        await model.logout()
        #expect(store.read() == nil)
        #expect(model.state == .signedOut)
        #expect(model.profile == nil)
        #expect(model.errorMessage != nil)
    }

    @Test func concurrentRefreshActionsSendOnlyOneRequest() async {
        let counter = RequestCounter()
        let client = IdentityClient(backend: self.client.backend) { request in
            counter.count += 1
            try await Task.sleep(for: .milliseconds(50))
            let body = #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"new-access","refreshToken":"new-refresh"}"#
            return (Data(body.utf8), HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!)
        }
        let memory = MemoryStore()
        memory.write(Tokens(access: "old-access", refresh: "old-refresh"))
        let model = IdentityViewModel(client: client, store: memory)
        model.state = .signedIn
        async let first: Void = model.refresh()
        async let second: Void = model.refresh()
        _ = await (first, second)
        #expect(counter.count == 1)
        #expect(memory.read()?.access == "new-access")
    }

    @Test func unavailableLabControlsStayDisabledWithoutShowingAnError() async {
        let offline = IdentityClient(backend: client.backend) { request in
            (Data("{}".utf8), HTTPURLResponse(url: request.url!, statusCode: 404, httpVersion: nil, headerFields: nil)!)
        }
        let model = IdentityViewModel(client: offline, store: MemoryStore())
        await model.checkLabControls()
        #expect(!model.labControlsAvailable)
        #expect(model.errorMessage == nil)
    }

    @Test func healthRequiresExplicitOptInForLabControls() async {
        for enabled in [true, false] {
            let model = model { request in
                #expect(request.url?.path == "/health")
                return (200, enabled ? #"{"status":"ok","labControlsEnabled":true}"# : #"{"status":"ok"}"#)
            }
            await model.checkLabControls()
            #expect(model.labControlsAvailable == enabled)
        }
    }

    @Test func backendChangeDiscardsLateRefresh() async {
        let pair = Tokens(access: "a", refresh: "b")
        store.write(pair)
        let (started, signal) = AsyncStream<Void>.makeStream()
        let (finish, release) = AsyncStream<Void>.makeStream()
        let old = IdentityClient(backend: client.backend) { request in
            signal.finish()
            for await _ in finish {}
            let body = #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"c","refreshToken":"d"}"#
            return (Data(body.utf8), HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!)
        }
        let model = IdentityViewModel(client: old, store: store)
        let pending = Task { await model.refresh() }
        for await _ in started {}
        old.deactivate()
        release.finish()
        await pending.value
        #expect(store.read() == pair)
        #expect(model.refreshedAt == nil)
        #expect(model.state == .signedOut)
        #expect(model.errorMessage == nil)
    }

    private func model(respond: @escaping @MainActor (URLRequest) -> (Int, String)) -> IdentityViewModel {
        let api = IdentityClient(backend: client.backend) { request in
            let (status, json) = respond(request)
            return (Data(json.utf8), HTTPURLResponse(url: request.url!, statusCode: status, httpVersion: nil, headerFields: nil)!)
        }
        return IdentityViewModel(client: api, store: store)
    }

    @Test func emailChangeUpdatesOnlyTheCurrentAccountAndKeepsCredentials() async {
        let model = model { request in
            switch request.url?.path {
            case "/api/v1/auth/login":
                return (200, #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accountId":"owner","accessToken":"a","refreshToken":"b"}"#)
            case "/api/v1/email/change":
                return (200, #"{"simulated":false,"message":"Requested","demoCode":"123456"}"#)
            case "/api/v1/email/verify":
                return (200, #"{"simulated":false,"message":"Changed","accountId":"owner","email":"new@example.test"}"#)
            default: return (404, "")
            }
        }
        await model.signIn(email: "first@example.test", password: "example", register: false)
        let previous = store.read()
        guard let code = await model.changeEmail("new@example.test") else {
            Issue.record("Missing development code")
            return
        }
        #expect(await model.verifyEmailChange(code))
        #expect(model.accountEmail == "new@example.test")
        #expect(model.state == .signedIn && store.read() == previous)
    }

    @Test func mfaCanRestartAfterExpiredChallenge() async {
        let attempts = RequestCounter()
        let model = model { request in
            if request.url?.path == "/api/v1/auth/login" {
                return (200, #"{"simulated":false,"authenticated":false,"sessionStatus":"mfa_pending","challengeId":"pending"}"#)
            }
            attempts.count += 1
            if attempts.count == 1 { return (401, "") }
            return (200, #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"a","refreshToken":"b"}"#)
        }
        model.emailScreen = true
        model.methodChooserPresented = true
        await model.signIn(email: "first@example.test", password: "example", register: false)
        #expect(!model.emailScreen && !model.methodChooserPresented)
        #expect(model.mfaChallengeId != nil && store.read() == nil)
        await model.verifyMfa("000000")
        #expect(model.errorMessage != nil && model.state == .signedOut)
        model.cancelMfa()
        #expect(model.mfaChallengeId == nil && model.methodChooserPresented)
        await model.signIn(email: "second@example.test", password: "example", register: false)
        await model.verifyMfa("123456")
        #expect(model.state == .signedIn && model.mfaChallengeId == nil)
        #expect(model.accountEmail == "second@example.test")
    }

    @Test func authenticatorSetupAndConfirmation() async throws {
        let requests = RequestCounter()
        let model = model { request in
            switch request.url?.path {
            case "/api/v1/auth/login":
                return (200, #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"a","refreshToken":"b"}"#)
            case "/api/v1/mfa/enrollment":
                requests.count += 1
                return (200, #"{"simulated":false,"message":"Pending","secret":"SAMPLE","provisioningUri":"otpauth://totp/Lab:test?secret=SAMPLE"}"#)
            case "/api/v1/mfa/enrollment/confirm":
                return (200, #"{"simulated":false,"message":"Confirmed","mfaEnabled":true}"#)
            default: return (404, "")
            }
        }
        await model.enrollMfa()
        #expect(requests.count == 0)
        await model.signIn(email: "learner@example.test", password: "example", register: false)
        await model.enrollMfa()
        await model.enrollMfa()
        #expect(requests.count == 1)
        let payload = try #require(model.mfaSetup?.qrPayload)
        #expect(AuthenticatorSetup.qrImage(for: payload) != nil)
        await model.enrollMfa(restart: true)
        #expect(requests.count == 2)
        await model.confirmMfa("abc123")
        #expect(!model.mfaEnabled)
        await model.confirmMfa("123456")
        #expect(model.mfaEnabled && model.mfaSetup == nil)
        await model.enrollMfa()
        #expect(requests.count == 2)
    }

    @Test func restoredProtectedAccountSkipsEnrollment() async {
        store.pair = Tokens(access: "a", refresh: "b")
        let model = model { request in
            #expect(request.httpMethod == "GET")
            return (200, #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","mfaEnabled":true}"#)
        }
        await model.restore()
        await model.enrollMfa()
        #expect(model.mfaEnabled && model.mfaSetup == nil)
    }

    @Test func rejectsMismatchedSetupQR() throws {
        let data = Data(#"{"simulated":false,"message":"Pending","secret":"SAMPLE","provisioningUri":"otpauth://totp/Lab:test?secret=OTHER"}"#.utf8)
        let setup = try AuthenticatorSetup(JSONDecoder().decode(OperationResponse.self, from: data))
        #expect(setup.qrPayload == nil)
    }

    @Test(arguments: [true, false])
    func endSessionAndSignInAgain(expire: Bool) async {
        let model = model { request in
            if request.url?.path == "/api/v1/auth/login" {
                return (200, #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"a","refreshToken":"b"}"#)
            }
            if request.url?.path == "/api/v1/mfa/enrollment" {
                return (200, #"{"simulated":false,"message":"Pending","secret":"SAMPLE"}"#)
            }
            return (200, #"{"simulated":false,"message":"ended"}"#)
        }
        await model.signIn(email: "first@example.test", password: "example", register: false)
        await model.enrollMfa()
        #expect(model.mfaSetup != nil)
        if expire { await model.expireSession() } else { await model.revokeSession() }
        #expect(model.sessionNotice == (expire ? .expired : .revoked))
        #expect(store.read() == nil && model.accountEmail == nil && model.mfaSetup == nil)
        await model.signIn(email: "second@example.test", password: "example", register: false)
        #expect(model.state == .signedIn && model.sessionNotice == nil)
    }

    @Test func registrationCodeIsIsolated() async {
        let model = model { _ in (200, #"{"simulated":true,"message":"sent","demoCode":"other"}"#) }
        model.restored = true
        model.state = .verification
        model.demoCode = "registration"
        model.startDemo()
        #expect(!model.methodChooserPresented)
        #expect(await model.startRecovery("test@example.test") == "other")
        #expect(model.demoCode == "registration")
    }

    @Test func storageSelectionAppliesToNextSession() throws {
        let backend = Backend("https://\(UUID().uuidString).test")!
        let storage = SwitchingTokenStore(backend: backend, mode: .memory)
        defer { try? storage.write(nil) }
        let pair = Tokens(access: "a", refresh: "b")
        try storage.write(pair)
        storage.mode = .keychain
        try storage.write(pair)
        let relaunched = SwitchingTokenStore(backend: backend, mode: .keychain)
        #expect(try relaunched.read() == nil)
        try relaunched.write(pair)
        let restored = SwitchingTokenStore(backend: backend, mode: .memory)
        #expect(try restored.read() == pair)
        try restored.write(nil)
        try restored.write(pair)
        #expect(try relaunched.read() == nil)
    }

    @Test(arguments: [true, false])
    func refreshRespectsRemainingLifetimeAndRotation(expired: Bool) async throws {
        store.write(Tokens(access: "a", refresh: "b"))
        let model = model { request in
            if request.url?.path == "/api/v1/session" {
                if expired { return (401, "") }
                return (200, #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","expiresInSeconds":15}"#)
            }
            #expect(String(decoding: request.httpBody ?? Data(), as: UTF8.self).contains(#""rotateRefreshToken":false"#))
            return (200, #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"c","refreshToken":"b","expiresInSeconds":900}"#)
        }
        model.rotateRefreshToken = false
        await model.restore()
        if !expired {
            model.refreshStrategy = .proactive
            model.refreshTimer(isActive: true)
            defer { model.refreshTimer(isActive: false) }
            for _ in 0..<40 where model.refreshedAt == nil {
                try await Task.sleep(for: .milliseconds(100))
            }
        }
        #expect(store.read()?.access == "c")
    }

    @Test(.enabled(if: ProcessInfo.processInfo.environment["LOCAL_KTOR"] == "1" ||
                   ProcessInfo.processInfo.environment["TEST_RUNNER_LOCAL_KTOR"] == "1"))
    func localJourney() async throws {
        let api = IdentityClient(backend: Backend("https://localhost:8443")!)
        let store = KeychainStore(backend: api.backend, service: UUID().uuidString)
        defer { try? store.write(nil) }
        try await api.checkHealth()
        var email = UUID().uuidString + "@example.test"
        let password = UUID().uuidString
        let model = IdentityViewModel(client: api, store: store)
        await model.signIn(email: email, password: password, register: true)
        try #require(model.state == .verification)
        let resumed = IdentityViewModel(client: api, store: store)
        await resumed.restore()
        try #require(resumed.state == .verification)
        guard let code = resumed.demoCode else {
            Issue.record("Start Ktor in development mode")
            return
        }
        await resumed.verify(code)
        try #require(resumed.state == .signedIn)
        let original = email
        email = UUID().uuidString + "@example.test"
        let changeCode = try #require(await resumed.changeEmail(email))
        try #require(await resumed.verifyEmailChange(changeCode))
        #expect(resumed.accountEmail == email.lowercased())
        let previous = try store.read()
        await resumed.refresh()
        let rotated = try store.read()
        let didRotate = rotated != nil && previous?.refresh != rotated?.refresh
        #expect(didRotate)
        // Ktor returns HTTP 200 with "anonymous" for a stale access token.
        guard let rotated else { return }
        try store.write(Tokens(access: "stale", refresh: rotated.refresh))
        await resumed.restore()
        try #require(resumed.state == .signedIn)
        await resumed.openProfile()
        #expect(resumed.profile?.email == email.lowercased())
        #expect(resumed.accountEmail == email.lowercased())
        await resumed.logout()
        #expect(try store.read() == nil)
        await resumed.signIn(email: original, password: password, register: false)
        #expect(resumed.state == .signedOut)
        resumed.errorMessage = nil
        await resumed.signIn(email: email, password: password, register: false)
        try #require(resumed.state == .signedIn)
        await resumed.logout()
        try store.write(previous)
        await resumed.restore()
        #expect(try store.read() == nil)
        #expect(resumed.state == .signedOut)

        guard let recoveryCode = await resumed.startRecovery(email) else {
            Issue.record("Start Ktor in development mode to expose the recovery code")
            return
        }
        let newPassword = UUID().uuidString
        await resumed.signIn(email: email, password: password, register: false)
        try #require(resumed.state == .signedIn)
        #expect(await resumed.completeRecovery(email: email, code: recoveryCode, password: newPassword))
        #expect(resumed.state == .signedOut)
        #expect(try store.read() == nil)
        await resumed.signIn(email: email, password: newPassword, register: false)
        #expect(resumed.state == .signedIn)
        await resumed.enrollMfa()
        guard let payload = resumed.mfaSetup?.qrPayload else {
            Issue.record("Expected an authenticator setup URI from local Ktor")
            return
        }
        let rendered = AuthenticatorSetup.qrImage(for: payload) != nil
        #expect(rendered)
        let ageResult = try await resumed.accounts.ageScenario("18-plus")
        #expect(ageResult.simulated)
        await resumed.logout()
    }
}
