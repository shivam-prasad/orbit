# Orbit

Orbit is a lightweight, local-first API client for developers who want a fast alternative to Postman-style tools without a mandatory cloud account. The current app is a React workbench running inside a Tauri desktop shell, backed by a local Spring Boot API engine.

Orbit is intentionally developer-focused:

- Fast local workflows
- Git-friendly collection files
- No cloud sync requirement
- Cross-platform desktop direction for macOS, Windows, and Linux
- Spring Boot backend that can still run independently for development and tests

## Current MVP Capabilities

- Build and execute `GET`, `POST`, `PUT`, `PATCH`, and `DELETE` requests.
- Configure URL, headers, query parameters, JSON body, form data, and URL-encoded body fields.
- Resolve `{{variable}}` values before request execution.
- Save local environments for reusable variables such as `{{baseUrl}}`, `{{token}}`, and `{{userId}}`.
- View status code, response headers, pretty JSON, response time, and response size.
- Create local collections and one-level folders on the filesystem.
- Save the current request into the active collection or folder.
- Restore saved requests from the collection sidebar.
- Preserve saved request `environmentId` and save-to-history preference where applicable.
- Keep a local history of the latest executed requests, with a per-request "Save to history" toggle.
- Import cURL commands into editable requests.
- Export the current request as cURL.
- Run as a native Tauri shell that starts the Spring Boot backend as a local sidecar.
- Protect sidecar API calls with a per-launch `X-Orbit-Sidecar-Token` when running inside Tauri.

## Prerequisites

- Java 17 or newer
- Node.js with npm
- pnpm
- Rust and Cargo for Tauri builds

The sidecar MVP currently requires local Java 17+ at runtime. Orbit does not bundle a JRE yet.

## Local Setup

```bash
pnpm install
```

For browser-based development, run the backend and frontend separately:

```bash
cd backend
./mvnw spring-boot:run
```

```bash
cd frontend
pnpm dev
```

The browser/dev frontend falls back to `http://localhost:8080`. You can override it with `VITE_ORBIT_API_BASE_URL`.

## Verification Commands

Backend tests:

```bash
cd backend
./mvnw test
```

Frontend unit tests:

```bash
cd frontend
pnpm test
```

Frontend build:

```bash
cd frontend
pnpm build
```

Frontend E2E smoke tests:

```bash
cd frontend
pnpm test:e2e
```

Tauri native build:

```bash
cd frontend
pnpm tauri build
```

On macOS, the generated app bundle is:

```text
frontend/src-tauri/target/release/bundle/macos/Orbit.app
```

Platform-specific installers and bundles are generated under:

```text
frontend/src-tauri/target/release/bundle/
```

## Backend API Surface

- `POST /api/requests/execute`
- `POST /api/curl/import`
- `POST /api/curl/export`
- `GET /api/collections`
- `GET /api/collections/{id}`
- `POST /api/collections`
- `DELETE /api/collections/{id}`

When the backend is launched by Tauri, `/api/**` requires the per-launch `X-Orbit-Sidecar-Token`. `/actuator/health` stays available for readiness checks.

Request history is stored locally alongside Orbit data. The request builder includes a "Save to history" toggle that is enabled by default. Sensitive values in request URLs, headers, and bodies are not redacted yet, so disable history before sending requests with secrets you do not want persisted locally.

Environment variables are also stored locally as JSON under the Orbit storage root. Environment values are plaintext for now, so avoid saving sensitive tokens or secrets until OS credential-store backed secret handling is added.

Collections are stored as local JSON under `~/.orbit/collections/<collection-id>/collection.json`. Saved requests include request configuration plus lightweight workbench metadata such as `environmentId` and `saveToHistory` when available, so selecting a saved request can restore the relevant environment and history preference.

## Notes

Spring Boot 3.5.15 is selected for the initial baseline because it supports Java 17 while staying on the mature 3.x line. Spring Boot 4.x can be evaluated once the MVP contract is stable.
