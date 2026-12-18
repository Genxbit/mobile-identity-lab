import CoreImage.CIFilterBuiltins
import SwiftUI
import UniformTypeIdentifiers

struct ProtectAccountView: View {
    let model: IdentityViewModel
    @State private var code = ""
    @State private var attempted = false

    var body: some View {
        JourneyDetail(icon: "shield", title: "Protect your account", subtitle: "Add an authenticator step to email sign-in.") {
            if model.state != .signedIn {
                Text("Sign in first to protect your test account.").font(.footnote).foregroundStyle(.secondary)
            } else if model.mfaEnabled {
                Label("Authenticator enabled", systemImage: "checkmark.shield.fill")
                    .font(.headline).foregroundStyle(.green)
            } else if let setup = model.mfaSetup {
                SetupOptions(setup: setup)
                    .disabled(model.busy != nil)
                TextField("6-digit authenticator code", text: $code)
                    .keyboardType(.numberPad).textContentType(.oneTimeCode)
                    .accessibilityLabel("6-digit authenticator code")
                    .privacySensitive().journeyField()
                    .disabled(model.busy != nil)
                Button {
                    Task {
                        await model.confirmMfa(code)
                        code = ""
                    }
                } label: {
                    JourneyActionLabel(title: "Confirm setup", busy: model.busy == .mfa)
                }
                .buttonStyle(.borderedProminent)
                .disabled(!AuthenticatorSetup.validCode(code) || model.busy != nil)
                Button("Get a new setup key") {
                    code = ""
                    Task { await model.enrollMfa(restart: true) }
                }
                .disabled(model.busy != nil)
            } else if !attempted || model.busy != nil {
                ProgressView("Preparing authenticator…")
            } else {
                Button("Retry") { Task { await model.enrollMfa() } }
                    .buttonStyle(.borderedProminent)
            }
            Text("The local server verifies TOTP codes. This does not send an email.")
                .font(.footnote).foregroundStyle(.secondary)
        }
        .task(id: model.state) {
            code = ""
            attempted = false
            guard model.state == .signedIn else { return }
            await model.enrollMfa()
            attempted = true
        }
    }
}

private struct SetupOptions: View {
    let setup: AuthenticatorSetup
    @State private var copied = false
    @State private var showQR = false

    var body: some View {
        Text("In your authenticator, add a time-based account named Mobile Identity Lab. Paste the setup key, then return here with the six-digit code.")
            .font(.subheadline).foregroundStyle(.secondary)
        Button {
            UIPasteboard.general.setItems(
                [[UTType.utf8PlainText.identifier: setup.key]],
                options: [.localOnly: true, .expirationDate: Date().addingTimeInterval(60)]
            )
            copied = true
            AccessibilityNotification.Announcement(String(localized: "Setup key copied")).post()
        } label: {
            if copied {
                Label("Setup key copied", systemImage: "checkmark")
            } else {
                Label("Copy setup key", systemImage: "doc.on.doc")
            }
        }
        .buttonStyle(.bordered)
        .sensoryFeedback(.success, trigger: copied) { _, value in value }
        .task(id: copied) {
            guard copied else { return }
            try? await Task.sleep(for: .seconds(3))
            copied = false
        }
        if let payload = setup.qrPayload {
            Button { showQR = true } label: {
                Label("Show QR code for another device", systemImage: "qrcode")
            }
            .sheet(isPresented: $showQR) { SetupQRCodeView(payload: payload) }
        }
        Text("Keep the key and QR code private. Confirm within 3 minutes.")
            .font(.footnote).foregroundStyle(.secondary)
    }
}

private struct SetupQRCodeView: View {
    let payload: String
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var phase

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 20) {
                    Text("Scan with your authenticator").font(.title2.bold())
                    if phase == .active, let image = AuthenticatorSetup.qrImage(for: payload) {
                        Image(image, scale: 1, label: Text("Authenticator setup QR code"))
                            .interpolation(.none).resizable().scaledToFit()
                            .padding(28).background(.white, in: RoundedRectangle(cornerRadius: 20))
                            .frame(maxWidth: 360).privacySensitive()
                    } else if phase == .active {
                        Text("QR code unavailable. Use the setup key instead.")
                    }
                    Text("Keep the key and QR code private. Confirm within 3 minutes.")
                        .font(.footnote).foregroundStyle(.secondary)
                }
                .multilineTextAlignment(.center).padding(24)
            }
            .navigationTitle("Authenticator setup").navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
        }
    }
}

extension AuthenticatorSetup {
    static func qrImage(for payload: String) -> CGImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(payload.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        return CIContext().createCGImage(output, from: output.extent)
    }
}

#Preview { NavigationStack { ProtectAccountView(model: previewModel()) } }
