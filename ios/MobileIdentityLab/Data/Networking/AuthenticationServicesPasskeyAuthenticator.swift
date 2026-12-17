import AuthenticationServices
import UIKit

@MainActor
final class AuthenticationServicesPasskeyAuthenticator: NSObject, PasskeyAuthenticator {
    private let relyingPartyID: String
    private var controller: ASAuthorizationController?
    private var continuation: CheckedContinuation<ASAuthorization, Error>?

    init(relyingPartyID: String) {
        self.relyingPartyID = relyingPartyID
    }

    func register(optionsJSON: String) async throws -> String {
        let options = try PasskeyOptions.registration(optionsJSON, relyingPartyID: relyingPartyID)
        let provider = ASAuthorizationPlatformPublicKeyCredentialProvider(relyingPartyIdentifier: options.relyingPartyID)
        let request = provider.createCredentialRegistrationRequest(
            challenge: options.challenge,
            name: options.name,
            userID: options.userID
        )
        request.displayName = options.displayName
        request.userVerificationPreference = .required
        guard let credential = try await perform(request).credential as? ASAuthorizationPlatformPublicKeyCredentialRegistration,
              let attestation = credential.rawAttestationObject else { throw PasskeyAuthenticatorError.invalidCredential }
        return try PasskeyOptions.registrationCredential(
            id: credential.credentialID,
            clientData: credential.rawClientDataJSON,
            attestation: attestation
        )
    }

    func authenticate(optionsJSON: String) async throws -> String {
        let options = try PasskeyOptions.assertion(optionsJSON, relyingPartyID: relyingPartyID)
        let provider = ASAuthorizationPlatformPublicKeyCredentialProvider(relyingPartyIdentifier: options.relyingPartyID)
        let request = provider.createCredentialAssertionRequest(challenge: options.challenge)
        request.userVerificationPreference = .required
        guard let credential = try await perform(request).credential as? ASAuthorizationPlatformPublicKeyCredentialAssertion else {
            throw PasskeyAuthenticatorError.invalidCredential
        }
        return try PasskeyOptions.assertionCredential(
            id: credential.credentialID,
            clientData: credential.rawClientDataJSON,
            authenticatorData: credential.rawAuthenticatorData,
            signature: credential.signature,
            userID: credential.userID
        )
    }

    private func perform(_ request: ASAuthorizationRequest) async throws -> ASAuthorization {
        try await withCheckedThrowingContinuation { continuation in
            guard self.continuation == nil else {
                continuation.resume(throwing: PasskeyAuthenticatorError.requestFailed)
                return
            }
            self.continuation = continuation
            let controller = ASAuthorizationController(authorizationRequests: [request])
            self.controller = controller
            controller.delegate = self
            controller.presentationContextProvider = self
            controller.performRequests()
        }
    }
}

extension AuthenticationServicesPasskeyAuthenticator: ASAuthorizationControllerDelegate {
    func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        continuation?.resume(returning: authorization)
        continuation = nil
        self.controller = nil
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        let failure: Error
        if let authorizationError = error as? ASAuthorizationError, authorizationError.code == .canceled {
            failure = CancellationError()
        } else {
            failure = PasskeyAuthenticatorError.requestFailed
        }
        continuation?.resume(throwing: failure)
        continuation = nil
        self.controller = nil
    }
}

extension AuthenticationServicesPasskeyAuthenticator: ASAuthorizationControllerPresentationContextProviding {
    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first(where: { $0.activationState == .foregroundActive })?.windows
            .first(where: \.isKeyWindow) ?? UIWindow()
    }
}
