import Foundation

@MainActor
struct AuthenticationRepository {
    let client: IdentityClient

    private struct Credentials: Encodable {
        let email: String
        let password: String
    }

    func register(email: String, password: String) async throws -> SessionResponse {
        try await client.request(.post, path: "api/v1/auth/register", body: JSONEncoder().encode(Credentials(email: email, password: password)))
    }

    func login(email: String, password: String) async throws -> SessionResponse {
        try await client.request(.post, path: "api/v1/auth/login", body: JSONEncoder().encode(Credentials(email: email, password: password)))
    }

    func passkeyRegistrationOptions(token: String) async throws -> PasskeyOptionsResponse {
        try await client.request(.post, path: "api/v1/passkeys/registration/options", token: token)
    }

    func verifyPasskeyRegistration(_ request: PasskeyVerificationRequest, token: String) async throws {
        let response: OperationResponse = try await client.request(
            .post, path: "api/v1/passkeys/registration/verify",
            body: JSONEncoder().encode(request), token: token
        )
        guard !response.simulated else { throw APIError.invalidResponse }
    }

    func passkeyAuthenticationOptions() async throws -> PasskeyOptionsResponse {
        try await client.request(.post, path: "api/v1/passkeys/authentication/options")
    }

    func verifyPasskeyAuthentication(_ request: PasskeyVerificationRequest) async throws -> SessionResponse {
        try await client.request(.post, path: "api/v1/passkeys/authentication/verify", body: JSONEncoder().encode(request))
    }

    func googleNonce() async throws -> ProviderNonceResponse {
        try await client.request(.post, path: "api/v1/providers/google/nonce")
    }

    func googleSignIn(idToken: String) async throws -> SessionResponse {
        try await client.request(.post, path: "api/v1/providers/google/sign-in", body: JSONEncoder().encode(GoogleSignInRequest(idToken: idToken)))
    }

    func facebookSignIn(accessToken: String) async throws -> SessionResponse {
        try await client.request(.post, path: "api/v1/providers/facebook/sign-in", body: JSONEncoder().encode(FacebookSignInRequest(accessToken: accessToken)))
    }

    func oidcNonce() async throws -> ProviderNonceResponse {
        try await client.request(.post, path: "api/v1/providers/oidc/nonce")
    }

    func oidcSignIn(idToken: String) async throws -> SessionResponse {
        try await client.request(.post, path: "api/v1/providers/oidc/sign-in", body: JSONEncoder().encode(OIDCSignInRequest(idToken: idToken)))
    }

    func verify(token: String, code: String?) async throws -> String? {
        struct Verification: Encodable { let code: String? }
        struct Result: Decodable { let simulated: Bool; let demoCode: String? }
        let result: Result = try await client.request(.post, path: "api/v1/auth/email/verify",
            body: JSONEncoder().encode(Verification(code: code)), token: token)
        guard !result.simulated else { throw APIError.invalidResponse }
        return result.demoCode
    }
}
