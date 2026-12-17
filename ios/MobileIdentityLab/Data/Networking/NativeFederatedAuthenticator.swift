import AppAuth
import FacebookCore
import FacebookLogin
import GoogleSignIn
import UIKit

// AppAuth invokes discovery completions on the main queue; this wrapper confines its Obj-C value there.
private struct ServiceConfigurationTransfer: @unchecked Sendable {
    let value: OIDServiceConfiguration
}

@MainActor
final class NativeFederatedAuthenticator: FederatedAuthenticator {
    private let configuration: IdentityProviderConfiguration
    private var authorizationFlow: OIDExternalUserAgentSession?

    init(configuration: IdentityProviderConfiguration) {
        self.configuration = configuration
    }

    func googleIDToken(nonce: String) async throws -> String {
        guard configuration.googleEnabled, let presenter = presentingViewController() else {
            throw FederatedAuthenticatorError.notConfigured
        }
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(
            clientID: configuration.googleClientID,
            serverClientID: configuration.googleServerClientID
        )
        return try await withCheckedThrowingContinuation { continuation in
            GIDSignIn.sharedInstance.signIn(
                withPresenting: presenter,
                hint: nil,
                additionalScopes: [],
                nonce: nonce
            ) { result, error in
                if let error {
                    continuation.resume(throwing: Self.isCancelled(error) ? CancellationError() : FederatedAuthenticatorError.requestFailed)
                } else if let token = result?.user.idToken?.tokenString, !token.isEmpty {
                    continuation.resume(returning: token)
                } else {
                    continuation.resume(throwing: FederatedAuthenticatorError.requestFailed)
                }
            }
        }
    }

    func facebookAccessToken() async throws -> String {
        guard configuration.facebookEnabled, let presenter = presentingViewController(),
              let loginConfiguration = LoginConfiguration(permissions: ["public_profile"], tracking: .enabled) else {
            throw FederatedAuthenticatorError.notConfigured
        }
        return try await withCheckedThrowingContinuation { continuation in
            LoginManager().logIn(viewController: presenter, configuration: loginConfiguration) { result in
                switch result {
                case .cancelled:
                    continuation.resume(throwing: CancellationError())
                case .failed:
                    continuation.resume(throwing: FederatedAuthenticatorError.requestFailed)
                case let .success(_, _, token):
                    if let token, !token.tokenString.isEmpty {
                        continuation.resume(returning: token.tokenString)
                    } else if AuthenticationToken.current != nil {
                        continuation.resume(throwing: FederatedAuthenticatorError.unsupportedFacebookToken)
                    } else {
                        continuation.resume(throwing: FederatedAuthenticatorError.requestFailed)
                    }
                }
            }
        }
    }

    func oidcIDToken(nonce: String) async throws -> String {
        guard configuration.oidcEnabled, let issuer = configuration.oidcIssuer,
              let redirectURI = configuration.oidcRedirectURI,
              let presenter = presentingViewController() else {
            throw FederatedAuthenticatorError.notConfigured
        }
        guard let verifier = OIDAuthorizationRequest.generateCodeVerifier(),
              let challenge = OIDAuthorizationRequest.codeChallengeS256(forVerifier: verifier),
              let state = OIDAuthorizationRequest.generateState() else {
            throw FederatedAuthenticatorError.requestFailed
        }
        return try await withCheckedThrowingContinuation { continuation in
            OIDAuthorizationService.discoverConfiguration(forIssuer: issuer) { service, error in
                let service = service.map(ServiceConfigurationTransfer.init)
                MainActor.assumeIsolated {
                    guard let service, error == nil else {
                        continuation.resume(throwing: FederatedAuthenticatorError.requestFailed)
                        return
                    }
                    let request = OIDAuthorizationRequest(
                        configuration: service.value,
                        clientId: self.configuration.oidcClientID,
                        clientSecret: nil,
                        scope: "openid profile email",
                        redirectURL: redirectURI,
                        responseType: OIDResponseTypeCode,
                        state: state,
                        nonce: nonce,
                        codeVerifier: verifier,
                        codeChallenge: challenge,
                        codeChallengeMethod: OIDOAuthorizationRequestCodeChallengeMethodS256,
                        additionalParameters: nil
                    )
                    self.authorizationFlow = OIDAuthState.authState(byPresenting: request, presenting: presenter) { authState, error in
                        let token = authState?.lastTokenResponse?.idToken
                        let cancelled = error.map(Self.isCancelled) ?? false
                        MainActor.assumeIsolated {
                            self.authorizationFlow = nil
                            if error != nil {
                                continuation.resume(throwing: cancelled ? CancellationError() : FederatedAuthenticatorError.requestFailed)
                            } else if let token, !token.isEmpty {
                                continuation.resume(returning: token)
                            } else {
                                continuation.resume(throwing: FederatedAuthenticatorError.requestFailed)
                            }
                        }
                    }
                }
            }
        }
    }

    func resumeAuthorization(with url: URL) {
        GIDSignIn.sharedInstance.handle(url)
        guard url.scheme == configuration.oidcRedirectURI?.scheme else { return }
        _ = try? authorizationFlow?.resumeExternalUserAgentFlow(url)
    }

    private func presentingViewController() -> UIViewController? {
        let scene = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }
        var controller = scene?.windows.first(where: \.isKeyWindow)?.rootViewController
        while let presented = controller?.presentedViewController { controller = presented }
        return controller
    }

    nonisolated private static func isCancelled(_ error: Error) -> Bool {
        let error = error as NSError
        return (error.domain == kGIDSignInErrorDomain && error.code == -5) ||
            (error.domain == OIDGeneralErrorDomain && error.code == OIDErrorCode.userCanceledAuthorizationFlow.rawValue)
    }
}
