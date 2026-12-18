import Foundation

private final class NoRedirects: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest,
                    completionHandler: @escaping @Sendable (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}

enum HTTPMethod: String {
    case get = "GET"
    case post = "POST"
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

    func request<Response: Decodable>(_ method: HTTPMethod, path: String, body: Data? = nil, token: String? = nil) async throws -> Response {
        var request = URLRequest(url: backend.url.appending(path: path))
        request.httpMethod = method.rawValue
        if let body {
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

    struct Health: Decodable {
        let status: String
        let labControlsEnabled: Bool?
    }

    @discardableResult
    func checkHealth() async throws -> Health {
        let health: Health = try await request(.get, path: "health")
        guard health.status == "ok" else { throw APIError.invalidResponse }
        return health
    }
}
