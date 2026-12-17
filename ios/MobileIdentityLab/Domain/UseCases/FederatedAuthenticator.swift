import Foundation

@MainActor
protocol FederatedAuthenticator {
    func googleIDToken(nonce: String) async throws -> String
    func facebookAccessToken() async throws -> String
    func oidcIDToken(nonce: String) async throws -> String
    func resumeAuthorization(with url: URL)
}

enum FederatedAuthenticatorError: Error {
    case notConfigured
    case unsupportedFacebookToken
    case requestFailed
}
