import SwiftUI

struct JourneyActionLabel: View {
    let title: String
    let busy: Bool
    var body: some View {
        HStack {
            Text(title).opacity(busy ? 0 : 1)
            if busy { ProgressView() }
        }.frame(maxWidth: .infinity)
    }
}
