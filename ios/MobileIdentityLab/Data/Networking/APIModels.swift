struct SessionResponse: Decodable {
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
    let simulated: Bool
    let message: String
    let demoCode: String?
    let secret: String?
    let provisioningUri: String?
    let mfaEnabled: Bool?
    let capabilities: [String: String]?
}
