import Foundation

enum APIError: Error {
    case http(Int), invalidResponse, expired, mfa, storage
}
