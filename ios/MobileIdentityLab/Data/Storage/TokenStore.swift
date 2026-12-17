@MainActor protocol TokenStore {
    func read() throws -> Tokens?
    func write(_ tokens: Tokens?) throws
}
