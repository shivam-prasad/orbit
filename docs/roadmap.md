# Orbit Roadmap

## Phase 1: MVP

- Request builder for GET, POST, PUT, PATCH, DELETE.
- URL, headers, query parameters, JSON body, multipart form data, and URL-encoded form body.
- Variable resolution with `{{name}}` syntax before execution.
- Response viewer with status, headers, pretty JSON, response time, and response size.
- Local collection and folder persistence.
- cURL import and export.
- Thin React workbench UI.
- Unit tests for request preparation, variable resolution, cURL handling, and filesystem persistence.

## Phase 2: Enhanced Developer Experience

- Environment manager with multiple environments per workspace.
- Request history and replay.
- Search across collections.
- Better cURL coverage and Postman/Insomnia/Bruno importers.
- Code generation snippets.
- Keyboard-first command palette.
- Tabs for multiple open requests.
- Diff-friendly collection file splitting if collection JSON grows too large.
- App packaging with a managed Spring Boot sidecar.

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
