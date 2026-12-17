import Foundation

@MainActor
struct AccountRepository {
    let client: IdentityClient
    private struct Email: Encodable { let email: String }
    private struct Code: Encodable { let code: String }
    private struct Recovery: Encodable { let email: String; let code: String; let newPassword: String }
    private struct EmailChange: Encodable { let newEmail: String }
    private struct Scenario: Encodable { let scenario: String }

    private func operation(_ path: String, body: Data = Data("{}".utf8), token: String? = nil) async throws -> OperationResponse {
        try await client.request(path, body: body, token: token)
    }

    func startRecovery(_ email: String) async throws -> OperationResponse {
        try await operation("api/v1/account-recovery", body: JSONEncoder().encode(Email(email: email)))
    }

    func completeRecovery(email: String, code: String, password: String) async throws -> OperationResponse {
        try await operation("api/v1/account-recovery/complete", body: JSONEncoder().encode(Recovery(email: email, code: code, newPassword: password)))
    }

    func requestEmailChange(_ email: String, token: String) async throws -> OperationResponse {
        try await operation("api/v1/email/change", body: JSONEncoder().encode(EmailChange(newEmail: email)), token: token)
    }

    func verifyEmailChange(_ code: String, token: String) async throws -> OperationResponse {
        try await operation("api/v1/email/verify", body: JSONEncoder().encode(Code(code: code)), token: token)
    }

    func ageScenario(_ scenario: String) async throws -> OperationResponse {
        try await operation("api/v1/age-assurance/simulate", body: JSONEncoder().encode(Scenario(scenario: scenario)))
    }
}
