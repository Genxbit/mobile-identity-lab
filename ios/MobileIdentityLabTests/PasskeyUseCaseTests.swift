import Foundation
import Testing
@testable import MobileIdentityLab

@MainActor
private final class FakePasskeyAuthenticator: PasskeyAuthenticator {
    var registrationOptions: String?
    var assertionOptions: String?

    func register(optionsJSON: String) async throws -> String {
        registrationOptions = optionsJSON
        return #"{"type":"public-key"}"#
    }

    func authenticate(optionsJSON: String) async throws -> String {
        assertionOptions = optionsJSON
        return #"{"type":"public-key"}"#
    }
}

@MainActor
struct PasskeyUseCaseTests {
    @Test func registrationAndDiscoverableSignInUseExplicitEndpoints() async throws {
        let paths = RequestPaths()
        let client = IdentityClient(backend: Backend("https://example.test")!) { request in
            paths.values.append(request.url!.path)
            let response: String
            switch request.url!.path {
            case "/api/v1/passkeys/registration/options":
                #expect(request.value(forHTTPHeaderField: "Authorization") == "Bearer account-token")
                response = #"{"simulated":false,"ceremonyId":"registration","optionsJson":"{}"}"#
            case "/api/v1/passkeys/registration/verify":
                #expect(request.value(forHTTPHeaderField: "Authorization") == "Bearer account-token")
                response = #"{"simulated":false,"message":"Passkey registered"}"#
            case "/api/v1/passkeys/authentication/options":
                response = #"{"simulated":false,"ceremonyId":"authentication","optionsJson":"{}"}"#
            case "/api/v1/passkeys/authentication/verify":
                response = #"{"simulated":false,"authenticated":true,"sessionStatus":"authenticated","accessToken":"access","refreshToken":"refresh"}"#
            default:
                Issue.record("Unexpected endpoint: \(request.url!.path)")
                response = "{}"
            }
            return (Data(response.utf8), HTTPURLResponse(url: request.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!)
        }
        let authenticator = FakePasskeyAuthenticator()
        let useCase = PasskeyUseCase(repository: AuthenticationRepository(client: client), authenticator: authenticator)

        try await useCase.register(token: "account-token")
        let session = try await useCase.authenticate()

        #expect(session.authenticated)
        #expect(paths.values == [
            "/api/v1/passkeys/registration/options",
            "/api/v1/passkeys/registration/verify",
            "/api/v1/passkeys/authentication/options",
            "/api/v1/passkeys/authentication/verify"
        ])
        #expect(authenticator.registrationOptions == "{}")
        #expect(authenticator.assertionOptions == "{}")
    }

    @Test func rejectedPasskeyVerificationDoesNotCreateSession() async throws {
        let client = IdentityClient(backend: Backend("https://example.test")!) { request in
            let status = request.url!.path.hasSuffix("/verify") ? 401 : 200
            let body = status == 401
                ? #"{"error":"Passkey sign-in could not be verified"}"#
                : #"{"simulated":false,"ceremonyId":"authentication","optionsJson":"{}"}"#
            return (Data(body.utf8), HTTPURLResponse(url: request.url!, statusCode: status, httpVersion: nil, headerFields: nil)!)
        }
        let useCase = PasskeyUseCase(
            repository: AuthenticationRepository(client: client),
            authenticator: FakePasskeyAuthenticator()
        )

        await #expect(throws: APIError.self) {
            try await useCase.authenticate()
        }
    }
}

@MainActor
private final class RequestPaths { var values: [String] = [] }
