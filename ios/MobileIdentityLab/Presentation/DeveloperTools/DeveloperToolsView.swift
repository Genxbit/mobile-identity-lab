import SwiftUI

struct DeveloperToolsView: View {
    @Bindable var model: IdentityViewModel
    @State var address: String
    @State private var backendSettings = false
    @State private var confirmReset = false
    let save: (Backend) -> Void

    var body: some View {
        NavigationStack {
            Form {
                Section("Backend connection") {
                    LabeledContent("Current backend", value: address)
                    Button("Configure backend", systemImage: "gearshape") { backendSettings = true }
                }

                Section("Feature status") {
                    if model.capabilities.isEmpty {
                        Text("Feature status unavailable").foregroundStyle(.secondary)
                    }
                    ForEach(model.capabilities.keys.sorted(), id: \.self) { feature in
                        LabeledContent(feature.replacingOccurrences(of: "_", with: " ").capitalized,
                                       value: model.capabilities[feature, default: "unknown"].replacingOccurrences(of: "-", with: " "))
                    }
                    Button("Refresh feature status") { Task { await model.loadCapabilities() } }
                }

                Section("Sanitized event log") {
                    if model.eventLog.isEmpty { Text("Actions appear here. No credentials or codes are recorded.").foregroundStyle(.secondary) }
                    ForEach(Array(model.eventLog.enumerated()), id: \.offset) { _, event in
                        Label(event, systemImage: "checkmark.circle").font(.subheadline)
                    }
                }

                Section("Development") {
                    Button("Reset lab data", role: .destructive) { confirmReset = true }
                        .disabled(!model.labControlsAvailable || model.busy != nil)
                    if !model.labControlsAvailable {
                        Text("Lab controls are unavailable. Enable them only on a trusted local Ktor server.")
                            .font(.footnote).foregroundStyle(.secondary)
                    }
                }
            }
            .navigationTitle("Developer tools")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { backendSettings = false; dismiss() } } }
            .sheet(isPresented: $backendSettings) {
                BackendView(address: address, save: { backend in address = backend.url.absoluteString; save(backend) })
            }
            .confirmationDialog("Reset local lab data?", isPresented: $confirmReset, titleVisibility: .visible) {
                Button("Reset lab", role: .destructive) { Task { await model.resetLab() } }
                Button("Cancel", role: .cancel) {}
            } message: { Text("This clears in-memory test accounts, sessions and credentials on this development backend.") }
            .alert("Couldn’t continue", isPresented: Binding(get: { model.errorMessage != nil }, set: { if !$0 { model.errorMessage = nil } })) {
                Button("Close", role: .cancel) {}
            } message: { Text(model.errorMessage ?? "") }
        }
    }

    @Environment(\.dismiss) private var dismiss
}

#Preview("Developer tools") {
    DeveloperToolsView(model: previewModel(), address: "https://example.test") { _ in }
}
