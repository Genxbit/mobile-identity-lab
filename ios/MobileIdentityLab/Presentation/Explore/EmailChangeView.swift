import SwiftUI

struct EmailChangeView: View {
    @Environment(\.dismiss) private var dismiss
    let model: IdentityViewModel
    @State private var newEmail = ""
    @State private var code = ""
    @State private var changeCode: String?

    var body: some View {
        JourneyDetail(icon: "envelope", title: "Manage your email", subtitle: "Change the email on this demo account.") {
            if let changeCode {
                Label("Simulated verification code", systemImage: "envelope.badge")
                Text(verbatim: changeCode).font(.title2.monospacedDigit()).textSelection(.enabled)
                TextField("Verification code", text: $code).keyboardType(.numberPad).textContentType(.oneTimeCode).journeyField()
                Button("Confirm email change") {
                    Task {
                        if await model.verifyEmailChange(code) {
                            self.changeCode = nil
                            newEmail = ""
                            dismiss()
                        }
                        code = ""
                    }
                }
                    .buttonStyle(.borderedProminent).disabled(code.count != 6 || model.busy != nil)
            } else {
                TextField("New test email", text: $newEmail).textInputAutocapitalization(.never).autocorrectionDisabled().keyboardType(.emailAddress).journeyField()
                Button {
                    Task { changeCode = await model.changeEmail(newEmail) }
                } label: { JourneyActionLabel(title: "Request email change", busy: model.busy == .lab) }
                    .buttonStyle(.borderedProminent)
                    .disabled(model.state != .signedIn || newEmail.isEmpty || model.busy != nil)
            }
            Text("This is simulated. No email is sent and mailbox access is not verified.")
                .font(.footnote).foregroundStyle(.secondary)
        }
        .onChange(of: model.state) {
            if model.state != .signedIn {
                changeCode = nil
                code = ""
                newEmail = ""
            }
        }
    }
}

#Preview { NavigationStack { EmailChangeView(model: previewModel(.signedIn)) } }
