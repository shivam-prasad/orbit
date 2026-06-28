# Orbit

Lightweight, local-first API client for developers who want a fast desktop alternative to Postman-style tools without a mandatory cloud account.

Orbit is currently a demo-ready MVP: a React workbench inside a Tauri desktop shell, backed by a local Spring Boot sidecar that stores collections, environments, and request history on the local filesystem.

## What Orbit Does

Orbit helps developers build, execute, organize, and replay HTTP API requests from a native desktop app:

- Build requests with `GET`, `POST`, `PUT`, `PATCH`, and `DELETE`.
- Configure URL, headers, query parameters, JSON body, form data, and URL-encoded body fields.
- Resolve environment variables such as `{{baseUrl}}`, `{{token}}`, and `{{userId}}`.
- View formatted responses with status, headers, response time, response size, pretty JSON, and raw body output.
- Save requests into local collections and one-level folders.
- Restore saved requests from the collection sidebar.
- Keep local request history with a per-request "Save to history" toggle.
- Import cURL commands into editable requests.
- Export the current request as cURL.

## Screenshots

![Orbit workbench with collection sidebar and request builder](docs/images/orbit-workbench.png)

![Orbit response viewer with formatted JSON body and response metrics](docs/images/orbit-response-viewer.png)

![Orbit environment variables panel with safe demo values](docs/images/orbit-environments.png)

## Feature Highlights

- **Local-first by default:** No mandatory account, cloud sync, or remote workspace.
- **Git-friendly storage:** Collections are stored as readable JSON files.
- **Native shell:** Tauri wraps the React workbench as a desktop app.
- **Spring Boot engine:** The backend owns request execution, persistence, cURL import/export, and variable resolution.
- **Managed sidecar:** The native app starts the Spring Boot backend from a bundled JAR using local Java 17+.
- **Sidecar token auth:** Tauri sessions protect `/api/**` with a per-launch `X-Orbit-Sidecar-Token`.
- **Plain workflow:** The backend can still run independently for browser development and tests.

## Demo Workflow

1. Open the Environment tab and add variables such as:

```text
baseUrl = http://localhost:8080
token = example-token
userId = 123
```

2. Create a request using variables, for example:

```text
GET {{baseUrl}}/actuator/health
```

3. Send the request and inspect the response viewer:

- status code
- response time
- response size
- formatted JSON body
- headers
- raw body

4. Create a collection, optionally create a folder, and save the current request into it.
5. Click the saved request in the collection sidebar to restore its method, URL, headers, query params, body, folder, `environmentId`, and save-to-history preference where applicable.
6. Use request history for quick replay, and turn off "Save to history" before sending requests with sensitive values you do not want stored locally.

## Architecture

```mermaid
flowchart LR
  React["React workbench UI"]
  Tauri["Tauri desktop shell"]
  Backend["Spring Boot sidecar"]
  Storage["Local JSON storage"]
  Target["HTTP target API"]

  React --> Tauri
  Tauri --> Backend
  Backend --> Storage
  Backend --> Target
```

At runtime, the native app starts and manages the Spring Boot backend:

1. Tauri locates the staged `backend/orbit-backend.jar` resource.
2. Tauri verifies Java 17+ is available locally.
3. Tauri starts the backend with `server.address=127.0.0.1` and `server.port=0`.
4. Spring Boot binds to a random local port and publishes that port to a temporary runtime file.
5. Tauri waits for `/actuator/health`.
6. Tauri passes the backend base URL and per-launch auth token to the React app.
7. React sends API calls to the local backend with `X-Orbit-Sidecar-Token`.

Browser development still works by running the backend separately with `./mvnw spring-boot:run`; the frontend falls back to `http://localhost:8080`.

## Local-First Storage

Orbit stores MVP data under the Orbit storage root:

```text
~/.orbit/
  collections/
    <collection-id>/
      collection.json
  environments/
    <environment-id>.json
  history/
    requests.json
```

Collection files remain readable and diff-friendly. A saved request includes request configuration plus lightweight workbench metadata such as `environmentId` and `saveToHistory` when available, so Orbit can restore the relevant request state later.

## Security And Privacy Notes

- Orbit does not require a cloud account for MVP workflows.
- Native sidecar sessions require a per-launch `X-Orbit-Sidecar-Token` for `/api/**`.
- `/actuator/health` remains unauthenticated so Tauri can perform readiness checks.
- Request history is stored locally as plaintext JSON. Disable "Save to history" before sending requests with secrets you do not want persisted.
- Environment values are stored locally as plaintext JSON. Avoid saving sensitive tokens until OS credential-store backed secret handling is added.
- Sidecar token auth reduces casual local access to the backend API, but it is not a hard sandbox against same-user local process inspection.

## Prerequisites

- Java 17 or newer
- Node.js with npm
- pnpm
- Rust and Cargo for Tauri builds

The current sidecar MVP requires local Java 17+ at runtime. Orbit does not bundle a JRE yet.

## Quick Start

Install dependencies:

```bash
pnpm install
```

Run backend and frontend for browser development:

```bash
cd backend
./mvnw spring-boot:run
```

```bash
cd frontend
pnpm dev
```

Build the native desktop app:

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

## Test And Build Commands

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

## Backend API Surface

- `POST /api/requests/execute`
- `POST /api/curl/import`
- `POST /api/curl/export`
- `GET /api/collections`
- `GET /api/collections/{id}`
- `POST /api/collections`
- `DELETE /api/collections/{id}`
- `GET /api/environments`
- `POST /api/environments`
- `GET /api/history`
- `DELETE /api/history`

## Current Limitations

- Native runtime requires Java 17+ installed locally.
- Orbit does not bundle a JRE yet.
- Collection folders are one level deep.
- Collection and folder rename, delete, and drag-drop organization are not implemented yet.
- Request history and environments are plaintext local JSON with no secret redaction.
- OS credential-store backed secret handling is not implemented yet.
- Tauri packaging is verified locally but not yet covered by CI.
- No cloud sync, team collaboration, mock servers, monitoring, billing, AI features, gRPC, or WebSockets.

## Roadmap

Near-term milestones:

1. Add collection and folder rename/delete controls with conservative filesystem-safe behavior.
2. Add keyboard-first collection search and request switching.
3. Harden local secret handling with OS credential-store integration for sensitive environment values.
4. Decide the production runtime strategy: bundled JRE first, then evaluate GraalVM/native backend later.
5. Add CI coverage for Tauri build prerequisites and native shell build where practical.

Longer-term ideas live in [docs/roadmap.md](docs/roadmap.md).

## Notes

Spring Boot 3.5.15 is selected for the initial baseline because it supports Java 17 while staying on the mature 3.x line. Spring Boot 4.x can be evaluated once the MVP contract is stable.
