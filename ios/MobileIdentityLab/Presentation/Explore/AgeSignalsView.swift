import SwiftUI

struct AgeSignalsView: View {
    @Bindable var model: IdentityViewModel
    @State private var scenario = "18-plus"
    private let scenarios = ["under-13", "13-15", "16-17", "18-plus", "unknown"]

    var body: some View {
        JourneyDetail(icon: "person.crop.circle.badge.checkmark", title: "Explore age signals", subtitle: "Try a sample scenario to see where age assurance can fit in an identity flow.") {
            Picker("Sample scenario", selection: $scenario) {
                ForEach(scenarios, id: \.self) { Text($0).tag($0) }
            }.pickerStyle(.menu)
            Button {
                Task { await model.testAgeScenario(scenario) }
            } label: { JourneyActionLabel(title: "Try sample scenario", busy: model.busy == .lab) }
                .buttonStyle(.borderedProminent).disabled(model.busy != nil)
            Text("Simulated input only. No age is verified, no provider account is linked, and access does not change.")
                .font(.footnote).foregroundStyle(.secondary)
        }
    }
}

#Preview { NavigationStack { AgeSignalsView(model: previewModel(.signedIn)) } }
