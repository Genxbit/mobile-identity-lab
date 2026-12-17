import SwiftUI

struct ProtectAccountView: View {
    @Bindable var model: IdentityViewModel
    @State private var code = ""

    var body: some View {
        JourneyDetail(icon: "shield", title: "Protect your account", subtitle: "Add an authenticator step to email sign-in.") {
            if model.state == .signedIn, let uri = model.mfaSetupURI {
                Text("Add this setup URI in your authenticator app. Keep it private; it contains the enrollment secret.")
                    .font(.footnote).foregroundStyle(.secondary)
                Text(uri).font(.caption.monospaced()).textSelection(.enabled)
                TextField("6-digit authenticator code", text: $code).keyboardType(.numberPad).textContentType(.oneTimeCode).journeyField()
                Button("Confirm setup") { Task { await model.confirmMfa(code); code = "" } }
                    .buttonStyle(.borderedProminent).disabled(code.count != 6 || model.busy != nil)
            } else {
                Button {
                    Task { await model.enrollMfa() }
                } label: {
                    JourneyActionLabel(title: "Set up authenticator", busy: model.busy == .mfa)
                }
                .buttonStyle(.borderedProminent).disabled(model.state != .signedIn || model.busy != nil)
                if model.state != .signedIn {
                    Text("Sign in first to protect your test account.").font(.footnote).foregroundStyle(.secondary)
                }
            }
            Text("The local server verifies TOTP codes. This does not send an email.")
                .font(.footnote).foregroundStyle(.secondary)
        }
    }
}

#Preview { NavigationStack { ProtectAccountView(model: previewModel(.signedIn)) } }
