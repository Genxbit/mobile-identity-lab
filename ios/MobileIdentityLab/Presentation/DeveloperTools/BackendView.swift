import SwiftUI

struct BackendView: View {
    @Environment(\.dismiss) private var dismiss
    @State var address: String
    @State private var checking = false
    @State private var checked: Backend?
    @State private var failed = false
    let save: (Backend) -> Void

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("HTTPS backend URL", text: $address)
                        .keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
                        .disabled(checking)
                    Button {
                        guard let backend = Backend(address) else { return }
                        checking = true
                        checked = nil
                        Task {
                            defer { checking = false }
                            do {
                                try await IdentityClient(backend: backend).checkHealth()
                                checked = backend
                            } catch { failed = true }
                        }
                    } label: {
                        HStack {
                            Text("Check connection")
                            if checking { ProgressView() }
                        }
                    }
                    .disabled(checking || Backend(address) == nil)
                    if checked != nil && checked == Backend(address) {
                        Label("Available", systemImage: "checkmark.circle.fill").foregroundStyle(.green)
                    }
                } footer: {
                    Text("Enter an HTTPS address with an optional port. Each backend has its own saved session.")
                }
            }
            .navigationTitle("Backend connection").navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        if let backend = Backend(address) { dismiss(); save(backend) }
                    }.disabled(checking || Backend(address) == nil)
                }
            }
            .alert("Backend unavailable", isPresented: $failed) {
                Button("Close", role: .cancel) {}
            } message: { Text("Check the backend address, server and HTTPS certificate.") }
        }
    }
}

#Preview("Connection") { BackendView(address: "https://localhost:8443") { _ in } }
