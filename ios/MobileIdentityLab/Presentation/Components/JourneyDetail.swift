import SwiftUI

struct JourneyDetail<Content: View>: View {
    let icon: String
    let title: String
    let subtitle: String
    @ViewBuilder let content: Content

    var body: some View {
        ScrollView {
            VStack(spacing: 20) {
                Image(systemName: icon).font(.system(size: 48, weight: .regular)).foregroundStyle(Color.accentColor)
                    .frame(width: 128, height: 128).background(Color.accentColor.opacity(0.10), in: RoundedRectangle(cornerRadius: 32))
                    .accessibilityHidden(true)
                Text(title).font(.title.bold())
                Text(subtitle).foregroundStyle(.secondary)
                VStack(spacing: 16) { content }.frame(maxWidth: .infinity)
            }
            .multilineTextAlignment(.center).padding(24).frame(maxWidth: 480).frame(maxWidth: .infinity)
        }
        .background(Color("Canvas").ignoresSafeArea())
        .navigationTitle("Identity Lab").navigationBarTitleDisplayMode(.inline)
    }
}

extension View {
    func journeyField() -> some View {
        padding(14).background(.background, in: RoundedRectangle(cornerRadius: 14))
    }
}
