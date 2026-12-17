import SwiftUI

struct RecoveryView: View {
    @Environment(\.dismiss) private var dismiss
    let model: IdentityViewModel
    @State private var email = ""
    @State private var code = ""
    @State private var password = ""
    @State private var recoveryCode: String?

    var body: some View {
        JourneyDetail(icon: "arrow.clockwise", title: "Recover access", subtitle: "Reset a local test account password.") {
            TextField("Test email", text: $email).textInputAutocapitalization(.never).autocorrectionDisabled().keyboardType(.emailAddress).journeyField()
            if let recoveryCode {
                Label("Simulated recovery code", systemImage: "envelope.badge")
                Text(verbatim: recoveryCode).font(.title2.monospacedDigit()).textSelection(.enabled)
                TextField("Recovery code", text: $code).keyboardType(.numberPad).textContentType(.oneTimeCode).journeyField()
                SecureField("New password (15–128 characters)", text: $password).journeyField()
                Button {
                    Task {
                        if await model.completeRecovery(email: email, code: code, password: password) {
                            self.recoveryCode = nil
                            email = ""
                            code = ""
                            password = ""
                            dismiss()
                        }
                    }
                } label: { JourneyActionLabel(title: "Complete recovery", busy: model.busy == .recovery) }
                    .buttonStyle(.borderedProminent)
                    .disabled(code.count != 6 || !(15...128).contains(password.unicodeScalars.count) || model.busy != nil)
            } else {
                Button {
                    Task { recoveryCode = await model.startRecovery(email) }
                } label: { JourneyActionLabel(title: "Start demo recovery", busy: model.busy == .recovery) }
                    .buttonStyle(.borderedProminent).disabled(email.isEmpty || model.busy != nil)
                Text("No email will be sent.").font(.footnote).foregroundStyle(.secondary)
            }
        }
    }
}

#Preview { NavigationStack { RecoveryView(model: previewModel()) } }
