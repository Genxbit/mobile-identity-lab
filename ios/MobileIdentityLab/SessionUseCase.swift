import Foundation

enum SessionState: Equatable {
    case signedOut, verification, signedIn
}

@MainActor
struct SessionUseCase {
    let repository: SessionRepository
    let store: any TokenStore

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
        return state
    }

    func restore() async throws -> SessionState {
        guard let tokens = try store.read() else { return .signedOut }
        let response: SessionResponse
        do {
            response = try await repository.status(tokens.access)
        } catch APIError.http(401) {
            return try await refresh()
        }
        guard !response.simulated else { throw APIError.invalidResponse }
        switch response.sessionStatus {
        case "anonymous", "expired":
            // Ktor reports anonymous when the access token has expired.
            return try await refresh()
        case "revoked":
            try store.write(nil)
            return .signedOut
        default:
            return try accept(response, restoring: true)
        }
    }

    func refresh() async throws -> SessionState {
        do {
            return try accept(await repository.refresh(tokens().refresh))
        } catch APIError.http(401) {
            try store.write(nil)
            throw APIError.expired
        }
    }

    func clearLocalSession() throws -> String {
        let token = try tokens().access
        try store.write(nil)
        return token
    }
}
