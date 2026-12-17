import Foundation

@MainActor final class SwitchingTokenStore: TokenStore {
    enum Mode: String, CaseIterable { case memory = "In memory", keychain = "Keychain" }
    private let memory = MemoryTokenStore()
    private let keychain: KeychainStore
    var mode: Mode

    init(backend: Backend, mode: Mode) {
        keychain = KeychainStore(backend: backend)
        self.mode = mode
    }

    func read() throws -> Tokens? {
        try memory.read() ?? keychain.read()
    }

    func write(_ tokens: Tokens?) throws {
        guard let tokens else {
            memory.write(nil)
            try keychain.write(nil)
            return
        }
        // Keep a refresh in the current store. New sessions use the picker.
        if memory.read() != nil {
            memory.write(tokens)
        } else if try mode == .keychain || keychain.read() != nil {
            try keychain.write(tokens)
        } else {
            memory.write(tokens)
        }
    }
}
