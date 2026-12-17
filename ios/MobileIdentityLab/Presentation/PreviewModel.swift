@MainActor
func previewModel(_ state: SessionState = .signedOut) -> IdentityViewModel {
    let client = IdentityClient(backend: Backend("https://example.test")!) { _ in
        throw APIError.invalidResponse
    }
    let model = IdentityViewModel(client: client, store: MemoryTokenStore())
    model.restored = true
    model.state = state
    return model
}
