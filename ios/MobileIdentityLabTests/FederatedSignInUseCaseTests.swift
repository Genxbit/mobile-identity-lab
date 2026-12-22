import Foundation
import Testing
@testable import MobileIdentityLab

@MainActor
private final class FakeFederatedAuthenticator: FederatedAuthenticator {
    var receivedGoogleNonce: String?
    var receivedOIDCNonce: String?

    func googleIDToken(nonce: String) async throws -> String {
        receivedGoogleNonce = nonce
        return "google-id-token"
    }

    func facebookAccessToken() async throws -> String { "facebook-access-token" }

    func oidcIDToken(nonce: String) async throws -> String {
        receivedOIDCNonce = nonce
        return "oidc-id-token"
    }

    func resumeAuthorization(with url: URL) {}
}

@MainActor
struct FederatedSignInUseCaseTests {
    @Test
    func appBundleIncludesSignInSettings() {
        // Unconfigured providers still have keys with empty or placeholder values.
        for key in ["GIDClientID", "GIDServerClientID", "GOOGLE_REVERSED_CLIENT_ID",
                    "FacebookAppID", "FacebookClientToken", "OIDC_ISSUER", "OIDC_CLIENT_ID",
                    "OIDC_REDIRECT_URI", "PASSKEY_RP_ID"] {
            #expect(Bundle.main.object(forInfoDictionaryKey: key) is String, "Missing \(key)")
        }
    }

    @Test func googlePassesServerNonceToAuthenticatorAndExchangesIDToken() async throws {
        let requests = ProviderRequests()
        let client = IdentityClient(backend: Backend("https://example.test")!) { request in
            requests.paths.append(request.url!.path)
            let body: String
            switch request.url!.path {
            case "/api/v1/providers/google/nonce":
                body = #"{"simulated":false,"nonce":"one-time-nonce"}"#
            case "/api/v1/providers/google/sign-in":
                let payload = try JSONSerialization.jsonObject(with: request.httpBody!) as! [String: String]
                #expect(payload["idToken"] == "google-id-token")
                body = #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"access","refreshToken":"refresh"}"#
            default:
                Issue.record("Unexpected endpoint: \(request.url!.path)")
                body = "{}"
            }
            return (Data(body.utf8), HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!)
        }
        let authenticator = FakeFederatedAuthenticator()
        let useCase = FederatedSignInUseCase(repository: AuthenticationRepository(client: client), authenticator: authenticator)

        let session = try await useCase.signInWithGoogle()

        #expect(session.authenticated)
        #expect(authenticator.receivedGoogleNonce == "one-time-nonce")
        #expect(requests.paths == ["/api/v1/providers/google/nonce", "/api/v1/providers/google/sign-in"])
    }

    @Test func facebookSendsAccessTokenToExplicitEndpoint() async throws {
        let client = IdentityClient(backend: Backend("https://example.test")!) { request in
            #expect(request.url!.path == "/api/v1/providers/facebook/sign-in")
            let payload = try JSONSerialization.jsonObject(with: request.httpBody!) as! [String: String]
            #expect(payload["accessToken"] == "facebook-access-token")
            let body = #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"access","refreshToken":"refresh"}"#
            return (Data(body.utf8), HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!)
        }
        let useCase = FederatedSignInUseCase(repository: AuthenticationRepository(client: client), authenticator: FakeFederatedAuthenticator())

        #expect(try await useCase.signInWithFacebook().authenticated)
    }

    @Test func oidcPassesServerNonceToAuthenticatorAndExchangesIDToken() async throws {
        let requests = ProviderRequests()
        let client = IdentityClient(backend: Backend("https://example.test")!) { request in
            requests.paths.append(request.url!.path)
            let body: String
            if request.url!.path == "/api/v1/providers/oidc/nonce" {
                body = #"{"simulated":false,"nonce":"oidc-one-time-nonce"}"#
            } else {
                #expect(request.url!.path == "/api/v1/providers/oidc/sign-in")
                let payload = try JSONSerialization.jsonObject(with: request.httpBody!) as! [String: String]
                #expect(payload["idToken"] == "oidc-id-token")
                body = #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"access","refreshToken":"refresh"}"#
            }
            return (Data(body.utf8), HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!)
        }
        let authenticator = FakeFederatedAuthenticator()
        let useCase = FederatedSignInUseCase(repository: AuthenticationRepository(client: client), authenticator: authenticator)

        #expect(try await useCase.signInWithOIDC().authenticated)
        #expect(authenticator.receivedOIDCNonce == "oidc-one-time-nonce")
        #expect(requests.paths == ["/api/v1/providers/oidc/nonce", "/api/v1/providers/oidc/sign-in"])
    }

    @Test func simulatedNonceIsRejectedBeforeOpeningProvider() async throws {
        let authenticator = FakeFederatedAuthenticator()
        let client = IdentityClient(backend: Backend("https://example.test")!) { request in
            let body = #"{"simulated":true,"nonce":"stub"}"#
            return (Data(body.utf8), HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!)
        }
        let useCase = FederatedSignInUseCase(repository: AuthenticationRepository(client: client), authenticator: authenticator)

        await #expect(throws: APIError.self) { try await useCase.signInWithGoogle() }
        #expect(authenticator.receivedGoogleNonce == nil)
    }
}

@MainActor
private final class ProviderRequests { var paths: [String] = [] }
