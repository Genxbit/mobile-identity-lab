import Foundation

@MainActor
struct PasskeyUseCase {
    let repository: AuthenticationRepository
    let authenticator: any PasskeyAuthenticator

    func register(token: String) async throws {
        let options = try await repository.passkeyRegistrationOptions(token: token)
        guard !options.simulated else { throw APIError.invalidResponse }
        let credential = try await authenticator.register(optionsJSON: options.optionsJson)
        try await repository.verifyPasskeyRegistration(
            PasskeyVerificationRequest(ceremonyId: options.ceremonyId, credentialJson: credential),
            token: token
        )
    }

    func authenticate() async throws -> SessionResponse {
        let options = try await repository.passkeyAuthenticationOptions()
        guard !options.simulated else { throw APIError.invalidResponse }
        let credential = try await authenticator.authenticate(optionsJSON: options.optionsJson)
        let response = try await repository.verifyPasskeyAuthentication(
            PasskeyVerificationRequest(ceremonyId: options.ceremonyId, credentialJson: credential)
        )
        guard !response.simulated else { throw APIError.invalidResponse }
        return response
    }
}
