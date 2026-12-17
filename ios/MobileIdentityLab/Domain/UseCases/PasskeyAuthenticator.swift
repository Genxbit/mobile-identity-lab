import Foundation

@MainActor
protocol PasskeyAuthenticator {
    func register(optionsJSON: String) async throws -> String
    func authenticate(optionsJSON: String) async throws -> String
}

enum PasskeyAuthenticatorError: Error {
    case invalidOptions
    case invalidCredential
    case requestFailed
}
