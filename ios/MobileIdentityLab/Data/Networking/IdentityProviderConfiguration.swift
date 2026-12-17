import Foundation

struct IdentityProviderConfiguration {
    let googleClientID: String
    let googleServerClientID: String
    let googleReversedClientID: String
    let facebookAppID: String
    let facebookClientToken: String
    let oidcIssuer: URL?
    let oidcClientID: String
    let oidcRedirectURI: URL?

    init(bundle: Bundle = .main) {
        googleClientID = bundle.string(forInfoDictionaryKey: "GIDClientID")
        googleServerClientID = bundle.string(forInfoDictionaryKey: "GIDServerClientID")
        googleReversedClientID = bundle.string(forInfoDictionaryKey: "GOOGLE_REVERSED_CLIENT_ID")
        facebookAppID = bundle.string(forInfoDictionaryKey: "FacebookAppID")
        facebookClientToken = bundle.string(forInfoDictionaryKey: "FacebookClientToken")
        oidcIssuer = bundle.string(forInfoDictionaryKey: "OIDC_ISSUER").httpsURL
        oidcClientID = bundle.string(forInfoDictionaryKey: "OIDC_CLIENT_ID")
        oidcRedirectURI = URL(string: bundle.string(forInfoDictionaryKey: "OIDC_REDIRECT_URI"))
    }

    var googleEnabled: Bool {
        !googleClientID.isEmpty && !googleServerClientID.isEmpty &&
            !googleReversedClientID.isEmpty && googleReversedClientID == googleClientID.reversedClientID
    }

    var facebookEnabled: Bool {
        !facebookAppID.isEmpty && facebookAppID != "0" &&
            !facebookClientToken.isEmpty && facebookClientToken != "YOUR_FACEBOOK_CLIENT_TOKEN"
    }

    var oidcEnabled: Bool {
        oidcIssuer != nil && !oidcClientID.isEmpty && oidcRedirectURI?.scheme == "dev.mobileidentitylab.ios"
    }
}

private extension Bundle {
    func string(forInfoDictionaryKey key: String) -> String {
        (object(forInfoDictionaryKey: key) as? String ?? "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }
}

private extension String {
    var reversedClientID: String {
        split(separator: ".").reversed().joined(separator: ".")
    }

    var httpsURL: URL? {
        guard let url = URL(string: self), url.scheme == "https", url.host != nil else { return nil }
        return url
    }
}
