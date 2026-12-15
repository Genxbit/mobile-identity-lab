# Mobile Identity Lab

Build a hands-on learning lab for native mobile identity and CIAM. Keep implementations simple, incremental, and useful for learning rather than production-ready.

## Guidelines

- Prefer native platform APIs and established security libraries; document simulated behavior.
- Avoid abstractions and dependencies without a current use. Pin stable dependency versions.
- Document decisions that affect future work.
- Never commit secrets or log credentials.
- Do not add authentication before its phase is selected.

## Project docs

Before changing structure or phase scope, read [project state](docs/PROJECT_STATE.md) and [architecture](docs/ARCHITECTURE.md). Keep them and the [OpenAPI contract](docs/api/openapi.yaml) current. See the [docs index](docs/README.md).
