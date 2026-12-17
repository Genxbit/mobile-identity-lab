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

    func verify(token: String, code: String?) async throws -> String? {
        struct Verification: Encodable { let code: String? }
        struct Result: Decodable { let simulated: Bool; let demoCode: String? }
        let result: Result = try await client.request(.post, path: "api/v1/auth/email/verify",
            body: JSONEncoder().encode(Verification(code: code)), token: token)
        guard !result.simulated else { throw APIError.invalidResponse }
        return result.demoCode
    }
}
