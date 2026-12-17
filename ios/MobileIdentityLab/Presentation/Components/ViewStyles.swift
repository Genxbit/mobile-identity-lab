import SwiftUI

extension View {
    func primaryAction() -> some View {
        buttonStyle(.borderedProminent).controlSize(.large).font(.headline)
    }

    func statusBadge() -> some View {
        font(.subheadline.weight(.medium)).padding(.horizontal, 16).padding(.vertical, 8)
            .background(.thinMaterial, in: Capsule())
    }

    func fieldStyle() -> some View {
        multilineTextAlignment(.leading).padding().background(.background, in: RoundedRectangle(cornerRadius: 14))
    }
}
