import SwiftUI

struct MethodChooserView: View {
    @Bindable var model: IdentityViewModel
    @State private var selected = "Email"
    private var methods: [(String, String, String)] {
        [
            ("Email", "envelope", "Available"),
            ("Passkey", "key", model.passkeyConfigured ? "Available" : "Domain setup required"),
            ("Google", "person.crop.circle", "Later phase"),
            ("Facebook", "person.2", "Later phase"),
            ("OIDC", "point.3.connected.trianglepath.dotted", "Not configured")
        ]
    }

    var body: some View {
        JourneyPage {
            Image(.lockedCard).resizable().scaledToFit().frame(maxWidth: 200).accessibilityHidden(true)
            Text("Choose a sign-in method").font(.title.bold())
            Text("Select how you want to explore the demo.").foregroundStyle(.secondary)
            VStack(spacing: 10) {
                ForEach(methods, id: \.0) { name, icon, status in
                    Button { if status == "Available" { selected = name } } label: {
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
                    .buttonStyle(.plain).disabled(status != "Available")
                }
            }
            Button("Continue") {
                if selected == "Email" {
                    model.emailScreen = true
                } else if selected == "Passkey" {
                    Task { await model.signInWithPasskey() }
                }
            }
            .primaryAction().disabled(
                model.busy != nil || (selected == "Email" ? false : selected == "Passkey" ? !model.passkeyConfigured : true)
            )
        }
        .navigationBarTitleDisplayMode(.inline)
    }
}

#Preview { NavigationStack { MethodChooserView(model: previewModel()) } }
