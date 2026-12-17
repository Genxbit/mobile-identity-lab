import Foundation

struct Backend: Equatable, Sendable {
    let url: URL

    init?(_ address: String) {
        guard var parts = URLComponents(string: address.trimmingCharacters(in: .whitespacesAndNewlines)),
              parts.scheme?.lowercased() == "https", let host = parts.host, !host.isEmpty,
              parts.user == nil, parts.password == nil, parts.query == nil, parts.fragment == nil,
              parts.path.isEmpty || parts.path == "/", (1...65535).contains(parts.port ?? 443)
        else { return nil }
        parts.path = ""
        parts.host = host.lowercased()
        parts.scheme = "https"
        if parts.port == 443 { parts.port = nil }
        guard let url = parts.url else { return nil }
        self.url = url
    }
}

enum APIError: Error {
    case http(Int), invalidResponse, expired, mfa, storage
}

private final class NoRedirects: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest,
                    completionHandler: @escaping @Sendable (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}

@MainActor
final class IdentityClient {
    let backend: Backend
    private let send: @MainActor (URLRequest) async throws -> (Data, URLResponse)
    private var active = true

    init(backend: Backend, send: @escaping @MainActor (URLRequest) async throws -> (Data, URLResponse) = {
        try await IdentityClient.session.data(for: $0)
    }) {
        self.backend = backend
        self.send = send
    }

    func deactivate() { active = false }

    private static let session: URLSession = {
        let config = URLSessionConfiguration.ephemeral
        config.urlCache = nil
        config.httpCookieStorage = nil
        config.timeoutIntervalForRequest = 12
        return URLSession(configuration: config, delegate: NoRedirects(), delegateQueue: nil)
    }()

    func request<Response: Decodable>(_ path: String, body: Data? = nil, token: String? = nil) async throws -> Response {
        var request = URLRequest(url: backend.url.appending(path: path))
        if let body {
            request.httpMethod = "POST"
            request.httpBody = body
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }
        if let token { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
        guard active else { throw CancellationError() }
        let (data, response): (Data, URLResponse)
        do {
            (data, response) = try await send(request)
        } catch where !active || Task.isCancelled {
            throw CancellationError()
        }
        guard active, !Task.isCancelled else { throw CancellationError() }
        guard let http = response as? HTTPURLResponse else { throw APIError.invalidResponse }
        guard http.statusCode == 200 else { throw APIError.http(http.statusCode) }
        return try JSONDecoder().decode(Response.self, from: data)
    }

    func checkHealth() async throws {
        struct Health: Decodable { let status: String }
        let health: Health = try await request("health")
        guard health.status == "ok" else { throw APIError.invalidResponse }
    }
}

struct SessionResponse: Decodable {
    let simulated: Bool
    let authenticated: Bool
    let sessionStatus: String
    let requiresMfa: Bool?
    let accessToken: String?
    let refreshToken: String?
    let demoCode: String?
}

struct Profile: Decodable {
    let displayName: String
    let email: String?
}

@MainActor struct AuthenticationRepository {
    let client: IdentityClient

    private struct Credentials: Encodable {
        let email: String
        let password: String
    }

    func register(email: String, password: String) async throws -> SessionResponse {
        try await client.request("api/v1/auth/register", body: JSONEncoder().encode(Credentials(email: email, password: password)))
    }

    func login(email: String, password: String) async throws -> SessionResponse {
        try await client.request("api/v1/auth/login", body: JSONEncoder().encode(Credentials(email: email, password: password)))
    }

    func verify(token: String, code: String?) async throws -> String? {
        struct Verification: Encodable { let code: String? }
        struct Result: Decodable { let simulated: Bool; let demoCode: String? }
        let result: Result = try await client.request("api/v1/auth/email/verify",
            body: JSONEncoder().encode(Verification(code: code)), token: token)
        guard !result.simulated else { throw APIError.invalidResponse }
        return result.demoCode
    }
}

@MainActor struct SessionRepository {
    let client: IdentityClient

    func status(_ token: String) async throws -> SessionResponse {
        try await client.request("api/v1/session", token: token)
    }

    func refresh(_ token: String) async throws -> SessionResponse {
        struct Refresh: Encodable { let refreshToken: String; let rotateRefreshToken = true }
        return try await client.request("api/v1/session/refresh", body: JSONEncoder().encode(Refresh(refreshToken: token)))
    }

    func logout(_ token: String) async throws {
        struct Result: Decodable { let simulated: Bool }
        let result: Result = try await client.request("api/v1/session/logout", body: Data("{}".utf8), token: token)
        guard !result.simulated else { throw APIError.invalidResponse }
    }
}

@MainActor struct ProfileRepository {
    let client: IdentityClient

    func profile(_ token: String) async throws -> Profile {
        struct Result: Decodable { let simulated: Bool; let profile: Profile }
        let result: Result = try await client.request("api/v1/profile", token: token)
        guard !result.simulated else { throw APIError.invalidResponse }
        return result.profile
    }
}
