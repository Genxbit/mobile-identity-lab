import SwiftUI

struct ProfileView: View {
    let profile: Profile
    var body: some View {
        List {
            Section {
                LabeledContent("Name", value: profile.displayName)
                if let email = profile.email { LabeledContent("Email", value: email) }
            } header: { Label("Access granted", systemImage: "lock.open.fill") }
            footer: { Text("The server checked your session before sharing this profile.") }
        }.navigationTitle("Protected profile")
    }
}

#Preview("Profile") { NavigationStack { ProfileView(profile: Profile(displayName: "Test User", email: "demo@example.test")) } }
