import SwiftUI

struct MethodChooserView: View {
    @Bindable var model: IdentityViewModel
    @State private var selected = "Email"
    private var methods: [(String, String, String, Bool)] {
        [
            ("Email", "envelope", "Available", true),
            ("Passkey", "key", model.passkeyConfigured ? "Available" : "Domain setup required", model.passkeyConfigured),
            ("Google", "person.crop.circle", model.googleConfigured ? "Available" : "Not configured", model.googleConfigured),
            ("Facebook", "person.2", model.facebookConfigured ? "Available" : "Not configured", model.facebookConfigured),
            ("OIDC", "point.3.connected.trianglepath.dotted", model.oidcConfigured ? "Available" : "Not configured", model.oidcConfigured)
        ]
    }

    var body: some View {
        JourneyPage {
            Image(.lockedCard).resizable().scaledToFit().frame(maxWidth: 200).accessibilityHidden(true)
            Text("Choose a sign-in method").font(.title.bold())
            Text("Select how you want to explore the demo.").foregroundStyle(.secondary)
            VStack(spacing: 10) {
                ForEach(methods, id: \.0) { name, icon, status, enabled in
                    Button { if enabled { selected = name } } label: {
                        HStack(spacing: 14) {
                            Image(systemName: icon).frame(width: 28)
                            Text(name).font(.body.weight(.medium))
                            Spacer()
                            if status != "Available" { Text(status).font(.caption).foregroundStyle(.secondary) }
                            Image(systemName: selected == name ? "largecircle.fill.circle" : "circle")
                                .foregroundStyle(selected == name ? Color.accentColor : Color.secondary)
                        }
                        .padding(14).contentShape(Rectangle())
                        .background(selected == name ? Color.accentColor.opacity(0.08) : Color(.secondarySystemGroupedBackground),
                                    in: RoundedRectangle(cornerRadius: 16))
                    }
                    .buttonStyle(.plain).disabled(!enabled)
                }
            }
            Button("Continue") {
                if selected == "Email" {
                    model.emailScreen = true
                } else if selected == "Passkey" {
                    Task { await model.signInWithPasskey() }
                } else if selected == "Google" {
                    Task { await model.signInWithGoogle() }
                } else if selected == "Facebook" {
                    Task { await model.signInWithFacebook() }
                } else if selected == "OIDC" {
                    Task { await model.signInWithOIDC() }
                }
            }
            .primaryAction().disabled(model.busy != nil || methods.first(where: { $0.0 == selected })?.3 != true)
        }
        .navigationBarTitleDisplayMode(.inline)
    }
}

#Preview { NavigationStack { MethodChooserView(model: previewModel()) } }
