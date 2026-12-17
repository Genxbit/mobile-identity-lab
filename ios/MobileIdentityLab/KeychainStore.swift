import Foundation
import Security

struct Tokens: Codable, Equatable {
    let access: String
    let refresh: String
}

protocol TokenStore {
    func read() throws -> Tokens?
    func write(_ tokens: Tokens?) throws
}

struct KeychainStore: TokenStore {
    let backend: Backend
    var service = "dev.mobileidentitylab.session"

    private var query: [String: Any] {
        [kSecClass as String: kSecClassGenericPassword,
         kSecAttrService as String: service,
         kSecAttrAccount as String: backend.url.absoluteString]
    }

    func read() throws -> Tokens? {
        var search = query
        search[kSecReturnData as String] = true
        var item: CFTypeRef?
        let status = SecItemCopyMatching(search as CFDictionary, &item)
        if status == errSecItemNotFound { return nil }
        guard status == errSecSuccess, let data = item as? Data,
              let tokens = try? JSONDecoder().decode(Tokens.self, from: data)
        else { throw APIError.storage }
        return tokens
    }

    func write(_ tokens: Tokens?) throws {
        guard let tokens else {
            let status = SecItemDelete(query as CFDictionary)
            guard status == errSecSuccess || status == errSecItemNotFound else { throw APIError.storage }
            return
        }
        let attributes: [String: Any] = [
            kSecValueData as String: try JSONEncoder().encode(tokens),
            kSecAttrAccessible as String: kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        ]
        var status = SecItemUpdate(query as CFDictionary, attributes as CFDictionary)
        if status == errSecItemNotFound {
            status = SecItemAdd(query.merging(attributes) { _, value in value } as CFDictionary, nil)
        }
        guard status == errSecSuccess else { throw APIError.storage }
    }
}
