import Foundation

enum PasskeyOptions {
    private struct Registration: Decodable {
        struct RelyingParty: Decodable { let id: String }
        struct User: Decodable { let id: String; let name: String; let displayName: String? }
        let challenge: String
        let rp: RelyingParty
        let user: User
    }

    private struct Assertion: Decodable {
        let challenge: String
        let rpId: String
    }

    struct RegistrationRequest {
        let challenge: Data
        let relyingPartyID: String
        let userID: Data
        let name: String
        let displayName: String
    }

    struct AssertionRequest {
        let challenge: Data
        let relyingPartyID: String
    }

    static func registration(_ json: String, relyingPartyID: String) throws -> RegistrationRequest {
        let options: Registration
        do { options = try JSONDecoder().decode(Registration.self, from: Data(json.utf8)) }
        catch { throw PasskeyAuthenticatorError.invalidOptions }
        guard options.rp.id == relyingPartyID,
              let challenge = decodeBase64URL(options.challenge),
              let userID = decodeBase64URL(options.user.id),
              !options.user.name.isEmpty else { throw PasskeyAuthenticatorError.invalidOptions }
        return RegistrationRequest(
            challenge: challenge,
            relyingPartyID: options.rp.id,
            userID: userID,
            name: options.user.name,
            displayName: options.user.displayName ?? options.user.name
        )
    }

    static func assertion(_ json: String, relyingPartyID: String) throws -> AssertionRequest {
        let options: Assertion
        do { options = try JSONDecoder().decode(Assertion.self, from: Data(json.utf8)) }
        catch { throw PasskeyAuthenticatorError.invalidOptions }
        guard options.rpId == relyingPartyID,
              let challenge = decodeBase64URL(options.challenge) else { throw PasskeyAuthenticatorError.invalidOptions }
        return AssertionRequest(challenge: challenge, relyingPartyID: options.rpId)
    }

    static func registrationCredential(id: Data, clientData: Data, attestation: Data) throws -> String {
        try encode([
            "id": base64URL(id),
            "rawId": base64URL(id),
            "type": "public-key",
            "authenticatorAttachment": "platform",
            "clientExtensionResults": [String: String](),
            "response": [
                "clientDataJSON": base64URL(clientData),
                "attestationObject": base64URL(attestation)
            ]
        ])
    }

    static func assertionCredential(id: Data, clientData: Data, authenticatorData: Data,
                                    signature: Data, userID: Data) throws -> String {
        try encode([
            "id": base64URL(id),
            "rawId": base64URL(id),
            "type": "public-key",
            "authenticatorAttachment": "platform",
            "clientExtensionResults": [String: String](),
            "response": [
                "clientDataJSON": base64URL(clientData),
                "authenticatorData": base64URL(authenticatorData),
                "signature": base64URL(signature),
                "userHandle": base64URL(userID)
            ]
        ])
    }

    static func base64URL(_ data: Data) -> String {
        data.base64EncodedString().replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_").replacingOccurrences(of: "=", with: "")
    }

    private static func decodeBase64URL(_ value: String) -> Data? {
        let base64 = value.replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
        let padded = base64 + String(repeating: "=", count: (4 - base64.count % 4) % 4)
        return Data(base64Encoded: padded)
    }

    private static func encode(_ credential: [String: Any]) throws -> String {
        guard JSONSerialization.isValidJSONObject(credential),
              let data = try? JSONSerialization.data(withJSONObject: credential, options: [.sortedKeys]),
              let json = String(data: data, encoding: .utf8) else { throw PasskeyAuthenticatorError.invalidCredential }
        return json
    }
}
