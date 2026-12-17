# iOS

The SwiftUI client is planned for iOS 17+. Implementation has not started. The Xcode project will live alongside Android and Ktor in this monorepo.

```text
ios/
├── MobileIdentityLab.xcodeproj
├── MobileIdentityLab/          # App target
├── MobileIdentityLabTests/     # Unit test target
└── README.md
```

Start with one project. Group features, repositories, use cases, networking and shared UI in folders as needed. See the [architecture](../docs/ARCHITECTURE.md#ios) for dependency injection and session handling.

| Phase | Demo |
| --- | --- |
| 10 | Configure local HTTPS, register, verify a test account, sign in, restore a Keychain session, open the protected profile and log out. |
| 11 | Explore MFA, recovery, session experiments, developer tools and simulated email change and age assurance. |
| 12 | Register and use passkeys with Apple Associated Domains and Ktor origin validation. |
| 13 | Add Google, Facebook and external OIDC with PKCE. Document configuration and device results. |

Follow the [roadmap](../docs/ROADMAP.md#phase-10--swiftui-foundation-and-first-ios-journey-next) and use the [Android design](../docs/design/phase-3-android/README.md) for shared artwork and journeys. Use native iOS navigation and controls. Email delivery remains simulated.
