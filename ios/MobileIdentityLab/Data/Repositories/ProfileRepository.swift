@MainActor
struct ProfileRepository {
    let client: IdentityClient

    func profile(_ token: String) async throws -> Profile {
        struct Result: Decodable { let simulated: Bool; let profile: Profile }
        let result: Result = try await client.request(.get, path: "api/v1/profile", token: token)
        guard !result.simulated else { throw APIError.invalidResponse }
        return result.profile
    }
}
