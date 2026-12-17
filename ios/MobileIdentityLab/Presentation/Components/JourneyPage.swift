import SwiftUI

struct JourneyPage<Content: View>: View {
    @ViewBuilder let content: Content
    var body: some View {
        ScrollView {
            VStack(spacing: 20) { content }
                .multilineTextAlignment(.center).frame(maxWidth: 480).padding(24)
                .frame(maxWidth: .infinity)
        }.scrollDismissesKeyboard(.interactively).background(Color("Canvas").ignoresSafeArea())
    }
}
