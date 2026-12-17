import SwiftUI

struct SessionView: View {
    @Bindable var model: IdentityViewModel
    @Binding var storageMode: SwitchingTokenStore.Mode
    let startDemo: () -> Void
    @State private var experimentsExpanded = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    Text("Session").font(.largeTitle.bold()).padding(.top, 8)
                    if model.sessionNotice != nil {
                        endedSessionCard
                    } else {
                        switch model.state {
                        case .signedOut: signedOutCard
                        case .verification: verificationCard
                        case .signedIn: activeSession
                        }
                    }
                }
                .padding(20).frame(maxWidth: 520).frame(maxWidth: .infinity)
            }
            .background(Color("Canvas").ignoresSafeArea())
            .navigationTitle("Identity Lab").navigationBarTitleDisplayMode(.inline)
            .toolbar { if model.busy != nil { ProgressView() } }
        }
        .alert("Couldn’t continue", isPresented: Binding(get: { model.errorMessage != nil }, set: { if !$0 { model.errorMessage = nil } })) {
            Button("Close", role: .cancel) {}
        } message: { Text(model.errorMessage ?? "") }
    }

    private var signedOutCard: some View {
        stateCard(icon: "lock.fill", title: "You’re signed out", detail: "Start a demo to explore a simulated session.") {
            Button(action: startDemo) {
                Label("Start a demo", systemImage: "arrow.right").frame(maxWidth: .infinity)
            }.buttonStyle(.borderedProminent)
        }
    }

    private var verificationCard: some View {
        stateCard(icon: "envelope.badge", title: "Verification needed", detail: "Continue the email verification step to open your profile.") {
            Button("Continue verification", action: startDemo).buttonStyle(.borderedProminent)
        }
    }

    private var endedSessionCard: some View {
        let revoked = model.sessionNotice == .revoked
        return stateCard(icon: revoked ? "hand.raised.fill" : "clock", title: revoked ? "Session revoked" : "Session expired",
                         detail: "Sign in again to continue.") {
            Button(action: startDemo) {
                Label("Sign in again", systemImage: "arrow.right").frame(maxWidth: .infinity)
            }.buttonStyle(.borderedProminent)
        }
    }

    private var activeSession: some View {
        VStack(spacing: 14) {
            VStack(alignment: .leading, spacing: 16) {
                Label("Signed in", systemImage: "checkmark.circle.fill")
                    .font(.subheadline.weight(.semibold)).foregroundStyle(.green)
                    .padding(.horizontal, 12).padding(.vertical, 7).background(.green.opacity(0.12), in: Capsule())
                HStack(spacing: 14) {
                    Image(systemName: "person.crop.square.fill").resizable().scaledToFit().foregroundStyle(Color.accentColor)
                        .frame(width: 68, height: 68).background(Color.accentColor.opacity(0.10), in: RoundedRectangle(cornerRadius: 16))
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Demo account").font(.headline)
                        Text(model.accountEmail ?? "Verified test account").font(.subheadline).foregroundStyle(.secondary)
                    }
                }
            }
            .padding(18).frame(maxWidth: .infinity, alignment: .leading)
            .background(.background, in: RoundedRectangle(cornerRadius: 22))

            Button { Task { await model.openProfile() } } label: {
                JourneyActionLabel(title: "Open protected profile", busy: model.busy == .profile)
            }.buttonStyle(.borderedProminent).disabled(model.busy != nil)
            Button { Task { await model.refresh() } } label: {
                JourneyActionLabel(title: "Refresh session", busy: model.busy == .refresh)
            }.buttonStyle(.bordered).disabled(model.busy != nil)
            Button(role: .destructive) { Task { await model.logout() } } label: {
                JourneyActionLabel(title: "Sign out", busy: model.busy == .logout)
            }.buttonStyle(.bordered).disabled(model.busy != nil)

            DisclosureGroup(isExpanded: $experimentsExpanded) {
                VStack(alignment: .leading, spacing: 16) {
                    Picker("Refresh strategy", selection: $model.refreshStrategy) {
                        ForEach(IdentityViewModel.RefreshStrategy.allCases, id: \.self) { Text($0.rawValue).tag($0) }
                    }.pickerStyle(.menu)
                    Picker("Token storage", selection: $storageMode) {
                        ForEach(SwitchingTokenStore.Mode.allCases, id: \.self) { Text($0.rawValue).tag($0) }
                    }
                    Text("The current session keeps its storage. This choice applies to the next session.").font(.footnote).foregroundStyle(.secondary)
                    Toggle("Rotate refresh token", isOn: $model.rotateRefreshToken)
                    if let time = model.refreshedAt {
                        Text("Last refreshed at \(time, style: .time)").font(.footnote).foregroundStyle(.secondary)
                    }
                    Divider()
                    Button("Clear local credentials") { Task { await model.clearLocalCredentials() } }
                    if model.labControlsAvailable {
                        Button("Expire demo session") { Task { await model.expireSession() } }
                        Button("Revoke demo session", role: .destructive) { Task { await model.revokeSession() } }
                    } else {
                        Text("Development controls are unavailable on this backend.").font(.footnote).foregroundStyle(.secondary)
                    }
                }
                .padding(.top, 14)
            } label: {
                Label("Session experiments", systemImage: "flask")
                    .font(.headline).frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(16).background(.background, in: RoundedRectangle(cornerRadius: 18))
        }
    }

    private func stateCard<Actions: View>(icon: String, title: String, detail: String,
                                           @ViewBuilder actions: () -> Actions) -> some View {
        VStack(spacing: 18) {
            Image(systemName: icon).font(.system(size: 48)).foregroundStyle(Color.accentColor)
                .frame(width: 150, height: 140).background(Color.accentColor.opacity(0.10), in: RoundedRectangle(cornerRadius: 38))
                .accessibilityHidden(true)
            Text(title).font(.title2.bold())
            Text(detail).foregroundStyle(.secondary)
            actions().frame(maxWidth: .infinity)
        }
        .multilineTextAlignment(.center).padding(24).frame(maxWidth: .infinity)
        .background(.background, in: RoundedRectangle(cornerRadius: 24))
    }
}

#Preview("Session signed out") {
    SessionView(model: previewModel(), storageMode: .constant(.memory), startDemo: {})
}

#Preview("Session active") {
    SessionView(model: previewModel(.signedIn), storageMode: .constant(.memory), startDemo: {})
}
