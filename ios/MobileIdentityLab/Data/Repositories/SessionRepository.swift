import Foundation

@MainActor
struct SessionRepository {
    let client: IdentityClient

    func status(_ token: String) async throws -> SessionResponse {
        try await client.request(.get, path: "api/v1/session", token: token)
    }

    func refresh(_ token: String, rotate: Bool = true) async throws -> SessionResponse {
        struct Refresh: Encodable { let refreshToken: String; let rotateRefreshToken: Bool }
        return try await client.request(.post, path: "api/v1/session/refresh", body: JSONEncoder().encode(Refresh(refreshToken: token, rotateRefreshToken: rotate)))
    }

    func logout(_ token: String) async throws {
        struct Result: Decodable { let simulated: Bool }
        let result: Result = try await client.request(.post, path: "api/v1/session/logout", body: Data("{}".utf8), token: token)
        guard !result.simulated else { throw APIError.invalidResponse }
    }
}
