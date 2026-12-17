import SwiftUI

struct ActionButton: View {
    let title: LocalizedStringResource
    let model: IdentityViewModel
    let action: IdentityViewModel.Action
    let run: @MainActor () async -> Void

    init(_ title: LocalizedStringResource, _ model: IdentityViewModel, _ action: IdentityViewModel.Action,
         _ run: @escaping @MainActor () async -> Void) {
        self.title = title
        self.model = model
        self.action = action
        self.run = run
    }

    var body: some View {
        Button { Task { await run() } } label: {
            Text(title).opacity(model.busy == action ? 0 : 1)
                .frame(maxWidth: .infinity)
                .overlay { if model.busy == action { ProgressView().tint(.white) } }
        }.primaryAction().disabled(model.busy != nil)
    }
}
