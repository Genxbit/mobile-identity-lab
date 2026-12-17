import SwiftUI

struct PasskeyJourneyView: View {
    @Bindable var model: IdentityViewModel

    var body: some View {
        JourneyDetail(icon: "key", title: "Set up a passkey", subtitle: "Passkeys use your device’s secure sign-in. The server verifies each registration.") {
            if !model.passkeyConfigured {
                Label("Configure a public RP domain to enable passkeys.", systemImage: "globe")
                    .font(.footnote).foregroundStyle(.secondary)
            } else if model.state != .signedIn {
                Label("Sign in with a verified email account first.", systemImage: "lock")
                    .font(.footnote).foregroundStyle(.secondary)
            } else {
                ActionButton("Create passkey", model, .passkeyRegistration, model.registerPasskey)
                Text("Passkey creation requires the RP domain’s public app association.")
                    .font(.footnote).foregroundStyle(.secondary)
            }
        }
    }
}

#Preview("Signed out") { NavigationStack { PasskeyJourneyView(model: previewModel()) } }
#Preview("Signed in") { NavigationStack { PasskeyJourneyView(model: previewModel(.signedIn)) } }
