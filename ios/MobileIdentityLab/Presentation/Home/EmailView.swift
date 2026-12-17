import SwiftUI

struct EmailView: View {
    let model: IdentityViewModel
    @State private var email = ""
    @State private var password = ""

    var body: some View {
        JourneyPage {
            Image(.lockedCard).resizable().scaledToFit().frame(maxWidth: 200).accessibilityHidden(true)
            Text("Sign in with email").font(.title.bold())
            Text("Use a test account.").foregroundStyle(.secondary)
            TextField("Test email", text: $email)
                .textInputAutocapitalization(.never).autocorrectionDisabled()
                .keyboardType(.emailAddress).textContentType(.username).fieldStyle()
            SecureField("Test password", text: $password).textContentType(.password).fieldStyle()
            Text("New passwords need 15–128 characters.").font(.footnote).foregroundStyle(.secondary).frame(maxWidth: .infinity, alignment: .leading)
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

#Preview("Email") { EmailView(model: previewModel()) }

#Preview("Loading") {
    let model = previewModel()
    model.busy = .login
    return EmailView(model: model)
}
