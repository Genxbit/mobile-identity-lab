import Foundation

@MainActor
struct AccountRepository {
    let client: IdentityClient

    private struct EmailRequest: Encodable {
        let email: String
    }

    private struct CodeRequest: Encodable {
        let code: String
    }

    private struct RecoveryRequest: Encodable {
        let email: String
        let code: String
        let newPassword: String
    }

    private struct EmailChangeRequest: Encodable {
        let newEmail: String
    }

    private struct AgeScenarioRequest: Encodable {
        let scenario: String
    }

    func startRecovery(_ email: String) async throws -> OperationResponse {
        try await client.request(
            .post,
            path: "api/v1/account-recovery",
            body: JSONEncoder().encode(EmailRequest(email: email))
        )
    }

    func completeRecovery(email: String, code: String, password: String) async throws -> OperationResponse {
        try await client.request(
            .post,
            path: "api/v1/account-recovery/complete",
            body: JSONEncoder().encode(
                RecoveryRequest(email: email, code: code, newPassword: password)
            )
        )
    }

    func requestEmailChange(_ email: String, token: String) async throws -> OperationResponse {
        try await client.request(
            .post,
            path: "api/v1/email/change",
            body: JSONEncoder().encode(EmailChangeRequest(newEmail: email)),
            token: token
        )
    }

    func verifyEmailChange(_ code: String, token: String) async throws -> OperationResponse {
        try await client.request(
            .post,
            path: "api/v1/email/verify",
            body: JSONEncoder().encode(CodeRequest(code: code)),
            token: token
        )
    }

    func ageScenario(_ scenario: String) async throws -> OperationResponse {
        try await client.request(
            .post,
            path: "api/v1/age-assurance/simulate",
            body: JSONEncoder().encode(AgeScenarioRequest(scenario: scenario))
        )
    }
}
