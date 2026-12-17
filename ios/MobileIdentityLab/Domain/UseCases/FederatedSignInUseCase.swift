import Foundation

@MainActor
struct FederatedSignInUseCase {
    let repository: AuthenticationRepository
    let authenticator: any FederatedAuthenticator

    func signInWithGoogle() async throws -> SessionResponse {
        let nonce = try await repository.googleNonce()
        guard !nonce.simulated, !nonce.nonce.isEmpty else { throw APIError.invalidResponse }
        let token = try await authenticator.googleIDToken(nonce: nonce.nonce)
        let response = try await repository.googleSignIn(idToken: token)
        return try realSession(response)
    }

    func signInWithFacebook() async throws -> SessionResponse {
        let token = try await authenticator.facebookAccessToken()
        return try realSession(try await repository.facebookSignIn(accessToken: token))
    }

    func signInWithOIDC() async throws -> SessionResponse {
        let nonce = try await repository.oidcNonce()
        guard !nonce.simulated, !nonce.nonce.isEmpty else { throw APIError.invalidResponse }
        let token = try await authenticator.oidcIDToken(nonce: nonce.nonce)
        let response = try await repository.oidcSignIn(idToken: token)
        return try realSession(response)
    }

    func resumeAuthorization(with url: URL) {
        authenticator.resumeAuthorization(with: url)
    }

    private func realSession(_ response: SessionResponse) throws -> SessionResponse {
        guard !response.simulated else { throw APIError.invalidResponse }
        return response
    }
}
