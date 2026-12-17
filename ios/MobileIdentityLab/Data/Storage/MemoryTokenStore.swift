@MainActor final class MemoryTokenStore: TokenStore {
    private var tokens: Tokens?
    func read() -> Tokens? { tokens }
    func write(_ tokens: Tokens?) { self.tokens = tokens }
}
