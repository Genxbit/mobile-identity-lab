struct SessionResponse: Decodable {
    var accountId: String?
    var email: String?
    let simulated: Bool
    let authenticated: Bool
    let sessionStatus: String
    let requiresMfa: Bool?
    let accessToken: String?
    let refreshToken: String?
    let demoCode: String?
    let challengeId: String?
    let mfaEnabled: Bool?
    let expiresInSeconds: Int?
}

struct OperationResponse: Decodable {
    var accountId: String?
    var email: String?
    let simulated: Bool
    let message: String
    let demoCode: String?
    let secret: String?
    let provisioningUri: String?
    let mfaEnabled: Bool?
    let capabilities: [String: String]?
}

struct PasskeyOptionsResponse: Decodable {
    let simulated: Bool
    let ceremonyId: String
    let optionsJson: String
}

struct PasskeyVerificationRequest: Encodable {
    let ceremonyId: String
    let credentialJson: String
}

struct ProviderNonceResponse: Decodable {
    let simulated: Bool
    let nonce: String
}

struct GoogleSignInRequest: Encodable { let idToken: String }
struct FacebookSignInRequest: Encodable { let accessToken: String }
struct OIDCSignInRequest: Encodable { let idToken: String }
