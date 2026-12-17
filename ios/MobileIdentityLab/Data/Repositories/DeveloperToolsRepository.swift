import Foundation

@MainActor
struct DeveloperToolsRepository {
    let client: IdentityClient

    func capabilities() async throws -> OperationResponse { try await client.request(.get, path: "api/v1/lab/capabilities") }

    func expireSession(token: String) async throws -> OperationResponse {
        try await client.request(.post, path: "api/v1/lab/session/expire", body: Data("{}".utf8), token: token)
    }

    func revokeSession(token: String) async throws -> OperationResponse {
        try await client.request(.post, path: "api/v1/lab/session/revoke", body: Data("{}".utf8), token: token)
    }

    func reset() async throws -> OperationResponse {
        try await client.request(.post, path: "api/v1/lab/reset", body: Data("{}".utf8))
    }
}
