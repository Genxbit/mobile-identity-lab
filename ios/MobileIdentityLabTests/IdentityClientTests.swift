import Foundation
import Testing
@testable import MobileIdentityLab

private final class MemoryStore: TokenStore {
    var pair: Tokens?
    func read() -> Tokens? { pair }
    func write(_ tokens: Tokens?) { pair = tokens }
}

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
                                      requiresMfa: false, accessToken: "a", refreshToken: "b", demoCode: nil)
        #expect(try sessions.accept(pending) == .verification)
        let active = SessionResponse(simulated: false, authenticated: true, sessionStatus: "authenticated",
                                     requiresMfa: false, accessToken: nil, refreshToken: nil, demoCode: nil)
        #expect(try sessions.accept(active, restoring: true) == .signedIn)
        #expect(store.read() == Tokens(access: "a", refresh: "b"))
        #expect(throws: APIError.self) { try sessions.accept(active) }
    }

    @Test func mfaLocksProfile() throws {
        store.write(Tokens(access: "old", refresh: "old"))
        let challenge = SessionResponse(simulated: false, authenticated: false, sessionStatus: "mfa_pending",
                                        requiresMfa: true, accessToken: nil, refreshToken: nil, demoCode: nil)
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

    @Test(.enabled(if: ProcessInfo.processInfo.environment["LOCAL_KTOR"] == "1"))
    func localJourney() async throws {
        let api = IdentityClient(backend: Backend("https://localhost:8443")!)
        let store = KeychainStore(backend: api.backend, service: UUID().uuidString)
        defer { try? store.write(nil) }
        try await api.checkHealth()
        let email = UUID().uuidString + "@example.test"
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
        #expect(resumed.profile != nil)
        await resumed.logout()
        #expect(try store.read() == nil)
        await resumed.signIn(email: email, password: password, register: false)
        try #require(resumed.state == .signedIn)
        await resumed.logout()
        try store.write(previous)
        await resumed.restore()
        #expect(try store.read() == nil)
        #expect(resumed.state == .signedOut)
    }
}
