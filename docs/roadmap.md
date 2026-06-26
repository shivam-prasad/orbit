# Orbit Roadmap

## Completed MVP Foundation

- Request builder for `GET`, `POST`, `PUT`, `PATCH`, and `DELETE`.
- URL, headers, query parameters, JSON body, multipart form data, and URL-encoded form body.
- Variable resolution with `{{name}}` syntax before execution.
- Response viewer with status, headers, pretty JSON, response time, and response size.
- Local collection and folder persistence.
- cURL import and export.
- Thin React workbench UI.
- Backend unit and integration coverage for controllers, filesystem persistence, cURL, and deterministic HTTP execution.
- Frontend unit coverage for core workbench flows.
- Playwright smoke coverage against real backend and frontend dev servers.
- Maven Wrapper for backend reproducibility.
- Tauri native shell build and launch verification.
- Tauri-managed Spring Boot sidecar using local Java 17+.
- Random local backend port publication and `/actuator/health` readiness.
- Sidecar startup diagnostics and local backend log capture.
- Per-launch sidecar API token for `/api/**` requests.
- Local default environment persistence for reusable `{{variables}}`.
- Polished response viewer with Body, Headers, and Raw sections.
- Local request history capped to the latest 50 executed requests.
- Request history plaintext warning and per-execution "Save to history" toggle.

## Next Recommended Milestones

1. Add CI coverage for Tauri build prerequisites and native shell build where practical.
2. Add a first-run/native runtime diagnostic screen or copyable diagnostics bundle for Java/sidecar failures.
3. Harden local secret handling with OS credential-store integration for sensitive environment values.
4. Decide the production runtime strategy: bundled JRE first, then evaluate GraalVM/native backend later.
5. Expand import/export compatibility based on real-world cURL/Postman/Bruno/Insomnia fixtures.

## Phase 2: Enhanced Developer Experience

- Environment manager with multiple environments per workspace.
- Request history and replay.
- Search across collections.
- Better cURL coverage and Postman/Insomnia/Bruno importers.
- Code generation snippets.
- Keyboard-first command palette.
- Tabs for multiple open requests.
- Diff-friendly collection file splitting if collection JSON grows too large.
- Native packaging hardening, including Java runtime strategy.

## Phase 3: Advanced Features

- Plugin API for auth providers, import/export formats, and request lifecycle hooks.
- Pre-request and post-response scripting in a sandbox.
- OAuth helpers and OS credential-store backed secret handling.
- Local-only history database with retention controls.
- Collection runner.
- OpenAPI import.
- Native app updater.

## Explicit V1 Non-Goals

- Team collaboration.
- Cloud sync.
- Mock servers.
- Monitoring.
- Billing.
- AI features.
- gRPC.
- WebSockets.
