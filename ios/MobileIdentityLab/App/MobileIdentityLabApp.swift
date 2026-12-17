import SwiftUI

@main
struct MobileIdentityLabApp: App {
    @UIApplicationDelegateAdaptor(MobileIdentityAppDelegate.self) private var appDelegate
    @AppStorage("backend") private var address = "https://localhost:8443"

    var body: some Scene {
        WindowGroup {
            let backend = Backend(address) ?? Backend("https://localhost:8443")!
            IdentityRoot(backend: backend) { address = $0.url.absoluteString }
                .id(backend.url)
        }
    }
}
