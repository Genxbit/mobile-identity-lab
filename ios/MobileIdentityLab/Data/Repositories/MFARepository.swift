import Foundation

@MainActor
struct MFARepository {
    let client: IdentityClient
    private struct Code: Encodable { let code: String }
    private struct Challenge: Encodable { let challengeId: String; let code: String }

    func verify(challengeId: String, code: String) async throws -> SessionResponse {
        try await client.request(.post, path: "api/v1/mfa/verify", body: JSONEncoder().encode(Challenge(challengeId: challengeId, code: code)))
    }

    func enroll(token: String) async throws -> OperationResponse {
        try await client.request(.post, path: "api/v1/mfa/enrollment", body: Data("{}".utf8), token: token)
    }

    func confirm(code: String, token: String) async throws -> OperationResponse {
        try await client.request(.post, path: "api/v1/mfa/enrollment/confirm", body: JSONEncoder().encode(Code(code: code)), token: token)
    }
}
