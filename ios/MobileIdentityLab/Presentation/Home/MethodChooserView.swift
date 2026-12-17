import SwiftUI

struct MethodChooserView: View {
    @Bindable var model: IdentityViewModel
    @State private var selected = "Email"
    private let methods = [
        ("Email", "envelope", "Available"),
        ("Passkey", "key", "Later phase"),
        ("Google", "person.crop.circle", "Later phase"),
        ("Facebook", "person.2", "Later phase"),
        ("OIDC", "point.3.connected.trianglepath.dotted", "Not configured")
    ]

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
            Button("Continue") { model.emailScreen = true }
                .primaryAction().disabled(selected != "Email" || model.busy != nil)
        }
        .navigationBarTitleDisplayMode(.inline)
    }
}

#Preview { NavigationStack { MethodChooserView(model: previewModel()) } }
