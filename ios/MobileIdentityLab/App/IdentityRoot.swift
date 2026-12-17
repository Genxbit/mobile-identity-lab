import SwiftUI

struct IdentityRoot: View {
    @State private var model: IdentityViewModel
    @Environment(\.scenePhase) private var scenePhase
    @State private var selectedTab = 0
    @AppStorage("tokenStorageMode") private var tokenStorageMode = SwitchingTokenStore.Mode.keychain.rawValue
    let save: (Backend) -> Void

    init(backend: Backend, save: @escaping (Backend) -> Void) {
        self.save = save
        let mode = SwitchingTokenStore.Mode(rawValue: UserDefaults.standard.string(forKey: "tokenStorageMode") ?? "Keychain") ?? .keychain
        let passkeyRPID = Bundle.main.object(forInfoDictionaryKey: "PASSKEY_RP_ID") as? String ?? "passkeys.example.test"
        let providerConfiguration = IdentityProviderConfiguration()
        _model = State(initialValue: IdentityViewModel(client: IdentityClient(backend: backend),
                                                       store: SwitchingTokenStore(backend: backend, mode: mode),
                                                       passkeyRPID: passkeyRPID,
                                                       providerConfiguration: providerConfiguration,
                                                       federatedAuthenticator: NativeFederatedAuthenticator(configuration: providerConfiguration)))
    }

    var body: some View {
        TabView(selection: $selectedTab) {
            HomeView(model: model) { backend in
                if backend != model.auth.client.backend { model.auth.client.deactivate() }
                save(backend)
            }
            .tabItem { Label("Home", systemImage: "house") }.tag(0)
            ExploreView(model: model).tabItem { Label("Explore", systemImage: "safari") }.tag(1)
            SessionView(model: model, storageMode: Binding(
                get: { SwitchingTokenStore.Mode(rawValue: tokenStorageMode) ?? .keychain },
                set: { tokenStorageMode = $0.rawValue; model.storage($0) }
            ), startDemo: { selectedTab = 0; model.startDemo() }).tabItem { Label("Session", systemImage: "creditcard") }.tag(2)
        }
        .sheet(isPresented: Binding(get: { model.profile != nil }, set: { if !$0 { model.profile = nil } })) {
            if let profile = model.profile {
                NavigationStack {
                    ProfileView(profile: profile)
                        .toolbar { Button("Done") { model.profile = nil } }
                }
            }
        }
        .task { await model.restore(); await model.loadCapabilities() }
        .onChange(of: model.refreshStrategy, initial: true) {
            model.refreshTimer(isActive: scenePhase == .active)
        }
        .onChange(of: scenePhase) { _, phase in
            model.refreshTimer(isActive: phase == .active)
            if phase == .active && model.refreshStrategy == .proactive && model.state == .signedIn {
                Task { await model.restore() }
            }
        }
        .onOpenURL { model.resumeProviderAuthorization(with: $0) }
        .onDisappear { model.refreshTimer(isActive: false) }
    }
}
