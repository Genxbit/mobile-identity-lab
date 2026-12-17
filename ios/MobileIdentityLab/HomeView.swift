import SwiftUI

struct HomeView: View {
    @Bindable var model: IdentityViewModel
    let save: (Backend) -> Void
    @State private var settings = false
    @State private var code = ""

    var body: some View {
        NavigationStack {
            JourneyPage {
                Image(model.state == .signedIn ? .unlockedCard : .lockedCard)
                    .resizable().scaledToFit().frame(maxWidth: 340).accessibilityHidden(true)
                if !model.restored {
                    ActionButton("Restore session", model, .restore, model.restore)
                    if model.busy == nil {
                        Button("Sign out", role: .destructive) { Task { await model.logout() } }
                    }
                } else {
                    switch model.state {
                    case .signedOut:
                        Text("Sign in, your way.").font(.largeTitle.bold())
                        Text("See how signing in unlocks a profile.").foregroundStyle(.secondary)
                        Button { model.emailScreen = true } label: {
                            Label("Sign in with email", systemImage: "envelope").frame(maxWidth: .infinity)
                        }.primaryAction().disabled(model.busy != nil)
                        Label("Signed out", systemImage: "lock.fill").statusBadge()
                    case .verification:
                        Text("Verify your email").font(.title.bold())
                        Text("Delivery is simulated. No email was sent. This code cannot prove mailbox access.")
                        if let demo = model.demoCode {
                            Text("Local development code").font(.caption.weight(.medium)).foregroundStyle(.secondary)
                            Text(verbatim: demo).font(.title.monospacedDigit()).textSelection(.enabled)
                        } else {
                            ActionButton("Show test code", model, .code) { await model.verify(nil) }
                        }
                        TextField("Verification code", text: $code)
                            .keyboardType(.numberPad).textContentType(.oneTimeCode).fieldStyle()
                        ActionButton("Verify email", model, .verify) {
                            await model.verify(code)
                            code = ""
                        }.disabled(code.isEmpty)
                        sessionActions
                    case .signedIn:
                        Text("You’re signed in").font(.largeTitle.bold())
                        Label("Verified account", systemImage: "checkmark.seal.fill").statusBadge()
                        ActionButton("Open protected profile", model, .profile, model.openProfile)
                        sessionActions
                    }
                }
            }
            .navigationTitle("Identity Lab")
            .toolbar {
                Button("Backend connection", systemImage: "gearshape") { settings = true }
                    .disabled(model.busy != nil)
            }
            .sheet(isPresented: $settings) {
                BackendView(address: model.auth.client.backend.url.absoluteString, save: save)
            }
            .navigationDestination(isPresented: $model.emailScreen) { EmailView(model: model) }
            .navigationDestination(isPresented: Binding(get: { model.profile != nil }, set: {
                if !$0 { model.profile = nil }
            })) {
                if let profile = model.profile { ProfileView(profile: profile) }
            }
        }
        .onChange(of: model.state) { code = "" }
        .alert("Couldn’t continue", isPresented: Binding(get: { model.errorMessage != nil }, set: {
            if !$0 { model.errorMessage = nil }
        })) { Button("Close", role: .cancel) {} } message: { Text(model.errorMessage ?? "") }
    }

    private var sessionActions: some View {
        VStack {
            Button { Task { await model.refresh() } } label: {
                if model.busy == .refresh { ProgressView() }
                else { Label("Refresh session", systemImage: "arrow.clockwise") }
            }
            if let time = model.refreshedAt {
                Text("Refreshed at \(time, style: .time)").font(.footnote).foregroundStyle(.secondary)
            }
            Button(role: .destructive) { Task { await model.logout() } } label: {
                if model.busy == .logout { ProgressView() } else { Text("Sign out") }
            }
        }.buttonStyle(.bordered).controlSize(.large).disabled(model.busy != nil)
    }
}

struct EmailView: View {
    let model: IdentityViewModel
    @State private var email = ""
    @State private var password = ""

    var body: some View {
        JourneyPage {
            Image(.lockedCard).resizable().scaledToFit().frame(maxWidth: 200).accessibilityHidden(true)
            Text("Sign in with email").font(.title.bold())
            Text("Use a test account. New passwords need 15–128 characters.").foregroundStyle(.secondary)
            TextField("Test email", text: $email)
                .textInputAutocapitalization(.never).autocorrectionDisabled()
                .keyboardType(.emailAddress).textContentType(.username).fieldStyle()
            SecureField("Test password", text: $password).textContentType(.password).fieldStyle()
            VStack(spacing: 12) {
                ActionButton("Sign in", model, .login) {
                    await model.signIn(email: email, password: password, register: false)
                }
                Button {
                    Task { await model.signIn(email: email, password: password, register: true) }
                } label: {
                    Group {
                        if model.busy == .register { ProgressView() } else { Text("Create test account") }
                    }.frame(maxWidth: .infinity)
                }.buttonStyle(.bordered).controlSize(.large)
                    .disabled(!(15...128).contains(password.unicodeScalars.count))
            }.disabled(email.isEmpty || password.isEmpty || model.busy != nil)
        }.navigationBarTitleDisplayMode(.inline).navigationBarBackButtonHidden(model.busy != nil)
    }
}

struct ProfileView: View {
    let profile: Profile
    var body: some View {
        List {
            Section {
                LabeledContent("Name", value: profile.displayName)
                if let email = profile.email { LabeledContent("Email", value: email) }
            } header: { Label("Access granted", systemImage: "lock.open.fill") }
            footer: { Text("The server checked your session before sharing this profile.") }
        }.navigationTitle("Protected profile")
    }
}

struct JourneyPage<Content: View>: View {
    @ViewBuilder let content: Content
    var body: some View {
        ScrollView {
            VStack(spacing: 20) { content }
                .multilineTextAlignment(.center).frame(maxWidth: 480).padding(24)
                .frame(maxWidth: .infinity)
        }.scrollDismissesKeyboard(.interactively).background(Color("Canvas").ignoresSafeArea())
    }
}

struct ActionButton: View {
    let title: LocalizedStringResource
    let model: IdentityViewModel
    let action: IdentityViewModel.Action
    let run: @MainActor () async -> Void

    init(_ title: LocalizedStringResource, _ model: IdentityViewModel, _ action: IdentityViewModel.Action,
         _ run: @escaping @MainActor () async -> Void) {
        self.title = title
        self.model = model
        self.action = action
        self.run = run
    }

    var body: some View {
        Button { Task { await run() } } label: {
            Text(title).opacity(model.busy == action ? 0 : 1)
                .frame(maxWidth: .infinity)
                .overlay { if model.busy == action { ProgressView().tint(.white) } }
        }.primaryAction().disabled(model.busy != nil)
    }
}

private extension View {
    func primaryAction() -> some View {
        buttonStyle(.borderedProminent).controlSize(.large).font(.headline)
    }

    func statusBadge() -> some View {
        font(.subheadline.weight(.medium)).padding(.horizontal, 16).padding(.vertical, 8)
            .background(.thinMaterial, in: Capsule())
    }

    func fieldStyle() -> some View {
        multilineTextAlignment(.leading).padding().background(.background, in: RoundedRectangle(cornerRadius: 14))
    }
}

private struct PreviewStore: TokenStore {
    func read() throws -> Tokens? { nil }
    func write(_ tokens: Tokens?) throws {}
}

@MainActor private func sample(_ state: SessionState = .signedOut) -> IdentityViewModel {
    let model = IdentityViewModel(client: IdentityClient(backend: Backend("https://example.test")!), store: PreviewStore())
    model.restored = true
    model.state = state
    return model
}

#Preview("Home") { HomeView(model: sample()) { _ in } }
#Preview("Email") { EmailView(model: sample()) }
#Preview("Verification") { HomeView(model: sample(.verification)) { _ in } }
#Preview("Signed in") { HomeView(model: sample(.signedIn)) { _ in }.preferredColorScheme(.dark) }
#Preview("Profile") { NavigationStack { ProfileView(profile: Profile(displayName: "Test User", email: "demo@example.test")) } }
#Preview("Loading") {
    let model = sample()
    model.busy = .login
    return EmailView(model: model)
}
#Preview("Error") {
    let model = sample()
    model.errorMessage = "Check your email and password."
    return HomeView(model: model) { _ in }
}
