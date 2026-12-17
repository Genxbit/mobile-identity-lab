import SwiftUI

struct ExploreView: View {
    @Bindable var model: IdentityViewModel

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    Text("Explore").font(.largeTitle.bold()).padding(.top, 8)
                    journey("Set up a passkey", icon: "key", destination: PasskeyJourneyView(model: model))
                    journey("Protect an account", icon: "shield", destination: ProtectAccountView(model: model))
                    journey("Recover access", icon: "arrow.clockwise", destination: RecoveryView(model: model))
                    journey("Manage your email", icon: "envelope", destination: EmailChangeView(model: model))
                    journey("Explore age signals", icon: "person.crop.circle.badge.checkmark", destination: AgeSignalsView(model: model))
                }
                .padding(20).frame(maxWidth: 520).frame(maxWidth: .infinity)
            }
            .background(Color("Canvas").ignoresSafeArea())
            .navigationTitle("Identity Lab").navigationBarTitleDisplayMode(.inline)
        }
        .alert("Couldn’t continue", isPresented: Binding(get: { model.errorMessage != nil }, set: { if !$0 { model.errorMessage = nil } })) {
            Button("Close", role: .cancel) {}
        } message: { Text(model.errorMessage ?? "") }
    }

    private func journey<Destination: View>(_ title: String, icon: String, destination: Destination) -> some View {
        NavigationLink(destination: destination) {
            HStack(spacing: 16) {
                Image(systemName: icon).font(.title2).foregroundStyle(Color.accentColor)
                    .frame(width: 56, height: 56).background(Color.accentColor.opacity(0.10), in: RoundedRectangle(cornerRadius: 16))
                Text(title).font(.headline).foregroundStyle(.primary)
                Spacer()
                Image(systemName: "chevron.right").font(.subheadline.weight(.semibold)).foregroundStyle(.secondary)
            }
            .padding(16).background(.background, in: RoundedRectangle(cornerRadius: 20))
        }
        .buttonStyle(.plain)
    }
}

#Preview("Explore") { ExploreView(model: previewModel()) }
