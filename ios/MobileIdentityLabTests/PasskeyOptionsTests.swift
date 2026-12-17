import Foundation
import Testing
@testable import MobileIdentityLab

struct PasskeyOptionsTests {
    @Test func registrationOptionsMapServerChallengeAndUserHandle() throws {
        let json = #"{"challenge":"AQID","rp":{"id":"example.test"},"user":{"id":"BAUG","name":"demo@example.test","displayName":"Demo"}}"#
        let options = try PasskeyOptions.registration(json, relyingPartyID: "example.test")
        #expect(options.challenge == Data([1, 2, 3]))
        #expect(options.userID == Data([4, 5, 6]))
        #expect(options.name == "demo@example.test")
        #expect(options.displayName == "Demo")
    }

    @Test func assertionOptionsRejectUnexpectedRelyingParty() {
        let json = #"{"challenge":"AQID","rpId":"other.test"}"#
        #expect(throws: PasskeyAuthenticatorError.self) {
            try PasskeyOptions.assertion(json, relyingPartyID: "example.test")
        }
    }

    @Test func malformedRegistrationOptionsAreRejected() {
        #expect(throws: PasskeyAuthenticatorError.self) {
            try PasskeyOptions.registration("{}", relyingPartyID: "example.test")
        }
    }

    @Test func assertionCredentialUsesWebAuthnBase64URLFields() throws {
        let json = try PasskeyOptions.assertionCredential(
            id: Data([1, 2, 3]), clientData: Data([4]), authenticatorData: Data([5]),
            signature: Data([6]), userID: Data([7])
        )
        let object = try #require(JSONSerialization.jsonObject(with: Data(json.utf8)) as? [String: Any])
        let response = try #require(object["response"] as? [String: String])
        #expect(object["id"] as? String == "AQID")
        #expect(object["rawId"] as? String == "AQID")
        #expect(response["clientDataJSON"] == "BA")
        #expect(response["authenticatorData"] == "BQ")
        #expect(response["signature"] == "Bg")
        #expect(response["userHandle"] == "Bw")
    }
}
