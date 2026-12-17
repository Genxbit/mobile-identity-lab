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
                    if model.mfaChallengeId != nil {
                        Text("Authenticator check").font(.title.bold())
                        Text("This test account requires a one-time authenticator code.").foregroundStyle(.secondary)
                        TextField("6-digit code", text: $code).keyboardType(.numberPad).textContentType(.oneTimeCode).fieldStyle()
                        ActionButton("Verify code", model, .mfa) { await model.verifyMfa(code); code = "" }.disabled(code.count != 6)
                        Button("Cancel and restart", role: .cancel) { model.cancelMfa() }
                            .disabled(model.busy != nil)
                        Text("Challenge expires automatically.").font(.caption).foregroundStyle(.secondary)
                    } else { switch model.state {
                    case .signedOut:
                        Text("Sign in, your way.").font(.largeTitle.bold())
                        Text("See how signing in unlocks a profile.").foregroundStyle(.secondary)
                        Button { model.startDemo() } label: {
                            Label("Start a demo", systemImage: "arrow.right").frame(maxWidth: .infinity)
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
                    case .signedIn:
                        Text("You’re signed in").font(.largeTitle.bold())
                        Label("Verified account", systemImage: "checkmark.seal.fill").statusBadge()
                        ActionButton("Open protected profile", model, .profile, model.openProfile)
                    } }
                }
            }
            .navigationTitle("Identity Lab")
            .toolbar {
                Button("Developer tools", systemImage: "gearshape") { settings = true }
                    .disabled(model.busy != nil)
            }
            .sheet(isPresented: $settings) {
                DeveloperToolsView(model: model, address: model.auth.client.backend.url.absoluteString, save: save)
            }
            .navigationDestination(isPresented: $model.emailScreen) { EmailView(model: model) }
            .navigationDestination(isPresented: $model.methodChooserPresented) { MethodChooserView(model: model) }
        }
        .onChange(of: model.state) { code = "" }
        .onChange(of: model.mfaChallengeId) { code = "" }
        .alert("Couldn’t continue", isPresented: Binding(get: { model.errorMessage != nil }, set: {
            if !$0 { model.errorMessage = nil }
        })) { Button("Close", role: .cancel) {} } message: { Text(model.errorMessage ?? "") }
    }

}

#Preview("Home") { HomeView(model: previewModel()) { _ in } }

#Preview("Verification") { HomeView(model: previewModel(.verification)) { _ in } }
#Preview("Signed in") { HomeView(model: previewModel(.signedIn)) { _ in }.preferredColorScheme(.dark) }

#Preview("Error") {
    let model = previewModel()
    model.errorMessage = "Check your email and password."
    return HomeView(model: model) { _ in }
}
