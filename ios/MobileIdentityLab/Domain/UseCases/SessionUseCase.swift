import Foundation

@MainActor
final class SessionUseCase {
    let repository: SessionRepository
    let store: any TokenStore

    private(set) var accountId: String?
    private(set) var mfaEnabled = false
    private(set) var email: String?
    private(set) var expiresAt: Date?

    init(repository: SessionRepository, store: any TokenStore) {
        self.repository = repository
        self.store = store
    }

    func tokens() throws -> Tokens {
        guard let tokens = try store.read() else { throw APIError.expired }
        return tokens
    }

    func accept(_ response: SessionResponse, restoring: Bool = false) throws -> SessionState {
        guard !response.simulated else { throw APIError.invalidResponse }
        if response.requiresMfa == true || response.sessionStatus == "mfa_pending" {
            try store.write(nil)
            throw APIError.mfa
        }
        let state: SessionState
        switch (response.sessionStatus, response.authenticated) {
        case ("authenticated", true): state = .signedIn
        case ("email_verification_required", false): state = .verification
        default: throw APIError.invalidResponse
        }
        if !restoring {
            guard let access = response.accessToken, !access.isEmpty,
                  let refresh = response.refreshToken, !refresh.isEmpty else { throw APIError.invalidResponse }
            try store.write(Tokens(access: access, refresh: refresh))
        }
        mfaEnabled = response.mfaEnabled == true
        accountId = response.accountId
        email = response.email
        expiresAt = response.expiresInSeconds.map { Date().addingTimeInterval(TimeInterval($0)) }
        return state
    }

    func confirmEmailChange(_ result: OperationResponse) throws {
        guard !result.simulated, let accountId, result.accountId == accountId,
              let address = result.email, !address.isEmpty else { throw APIError.invalidResponse }
        email = address
    }

    func restore(rotate: Bool) async throws -> SessionState {
        guard let tokens = try store.read() else { return .signedOut }
        let response: SessionResponse
        do {
            response = try await repository.status(tokens.access)
        } catch APIError.http(401) {
            return try await refresh(rotate: rotate)
        }
        guard !response.simulated else { throw APIError.invalidResponse }
        switch response.sessionStatus {
        case "anonymous", "expired":
            // Ktor reports anonymous when the access token has expired.
            return try await refresh(rotate: rotate)
        case "revoked":
            try store.write(nil)
            return .signedOut
        default:
            return try accept(response, restoring: true)
        }
    }

    func refresh(rotate: Bool = true) async throws -> SessionState {
        do {
            return try accept(await repository.refresh(tokens().refresh, rotate: rotate))
        } catch APIError.http(401) {
            try store.write(nil)
            throw APIError.expired
        }
    }
}
