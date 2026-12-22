# Project documentation

Use these documents as the persistent project context across work sessions:

- [Project state and phase tracker](PROJECT_STATE.md) — what is implemented, what is explicitly out of scope, and the next open decisions.
- [Architecture](ARCHITECTURE.md) — Android and Ktor architecture and the SwiftUI client.
- [iOS setup](../README.md#ios) — Xcode, Simulator, HTTPS, physical-device setup and tests.
- [Authorization flow guide](AUTHORIZATION_GUIDE.md) — Ktor request flows, sequence diagrams and Android and iOS examples.
- [Phase 3 Android demo design](design/phase-3-android/README.md) — mockups, artwork, icons, and interaction decisions.
- [Implementation roadmap](ROADMAP.md) — planned sequence for replacing stubs with real learning implementations.
- [Feature implementation matrix](FEATURE_MATRIX.md) — current stubbed/real status.
- [Security guidance and control matrix](SECURITY_GUIDANCE.md) — current security choices, evidence, and known gaps.
- [Backend API contract](api/openapi.yaml) — OpenAPI description of the implemented Ktor endpoints.

Update project state when a phase or meaningful checkpoint changes. Update architecture and API docs alongside code changes that alter those contracts. Keep `AGENTS.md` focused on durable working rules and pointers to these documents.
