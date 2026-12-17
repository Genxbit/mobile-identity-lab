import Foundation
import Observation

@MainActor @Observable
final class IdentityViewModel {
    enum Action { case restore, register, login, verify, code, profile, refresh, logout }

    let auth: AuthenticationRepository
    let session: SessionUseCase
    let profiles: ProfileRepository
    var state = SessionState.signedOut
    var demoCode: String?
    var profile: Profile?
    var busy: Action?
    var errorMessage: String?
    var emailScreen = false
    var restored = false
    var refreshedAt: Date?

    init(client: IdentityClient, store: any TokenStore) {
        auth = AuthenticationRepository(client: client)
        session = SessionUseCase(repository: SessionRepository(client: client), store: store)
        profiles = ProfileRepository(client: client)
    }

    func restore() async {
        await perform(.restore) {
            state = try await session.restore()
            restored = true
            if state == .verification {
                demoCode = try await auth.verify(token: session.tokens().access, code: nil)
            }
        }
    }

    func signIn(email: String, password: String, register: Bool) async {
        await perform(register ? .register : .login) {
            let address = email.trimmingCharacters(in: .whitespacesAndNewlines)
            let response = register
                ? try await auth.register(email: address, password: password)
                : try await auth.login(email: address, password: password)
            state = try session.accept(response)
            demoCode = response.demoCode
            emailScreen = false
        }
    }

    func verify(_ code: String?) async {
        await perform(code == nil ? .code : .verify) {
            demoCode = try await auth.verify(token: session.tokens().access, code: code)
            if code != nil {
                state = try await session.restore()
            }
        }
    }

    func openProfile() async {
        await perform(.profile) {
            profile = try await profiles.profile(session.tokens().access)
        }
    }

    func refresh() async {
        await perform(.refresh) {
            state = try await session.refresh()
            refreshedAt = Date()
        }
    }

    func logout() async {
        await perform(.logout) {
            let token = try session.clearLocalSession()
            reset()
            do {
                try await session.repository.logout(token)
            } catch is CancellationError {
                return
            } catch {
                errorMessage = String(localized: "Signed out on this device. The server could not confirm session revocation.")
            }
        }
    }

    private func reset() {
        state = .signedOut
        restored = true
        refreshedAt = nil
        profile = nil
        demoCode = nil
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
            errorMessage = String(localized: "This account requires an authenticator code. Use the Android app to complete sign-in.")
        } catch APIError.expired {
            reset()
            errorMessage = String(localized: "Your session has ended. Sign in again.")
        } catch APIError.storage {
            errorMessage = String(localized: "Couldn’t access Keychain. Unlock your device and try again.")
        } catch APIError.http(409) {
            errorMessage = String(localized: "This account already exists. Sign in if verified, or try a new test address.")
        } catch APIError.http(401) {
            errorMessage = action == .login
                ? String(localized: "Check your email and password and make sure the account is verified.")
                : String(localized: "Refresh your session and try again.")
        } catch APIError.http(400) {
            errorMessage = action == .register
                ? String(localized: "Check the email address and use a password of 15–128 characters.")
                : String(localized: "Check the code. If it expired, sign out and create a new test account.")
        } catch is URLError {
            errorMessage = String(localized: "Check the backend address, server and HTTPS certificate.")
        } catch {
            errorMessage = String(localized: "The server couldn’t complete the request. Please try again.")
        }
    }
}
