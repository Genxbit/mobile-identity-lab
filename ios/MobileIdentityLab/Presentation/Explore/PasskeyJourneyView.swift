import SwiftUI

struct PasskeyJourneyView: View {
    var body: some View {
        JourneyDetail(icon: "key", title: "Set up a passkey", subtitle: "Passkeys use your device’s secure sign-in. This journey will be available in a later phase.") {
            Label("Available in Phase 12", systemImage: "clock").foregroundStyle(.secondary)
        }
    }
}

#Preview { NavigationStack { PasskeyJourneyView() } }
