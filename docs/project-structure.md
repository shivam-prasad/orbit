# Project Structure

```text
Orbit/
  README.md
  docs/
    architecture.md
    project-structure.md
    roadmap.md
  backend/
    pom.xml
    src/main/java/dev/orbit/
      OrbitApplication.java
      domain/
        model/              Core request, response, collection, environment models
        port/               Interfaces for transport, collection storage, environment storage, history storage, IDs
      application/
        service/            Variable resolution, request preparation
        usecase/            User-facing application actions
      infrastructure/
        config/             Spring configuration, CORS, properties, IDs
        curl/               cURL import/export
        filesystem/         Local collection, environment, and request history repositories
        http/               JDK HttpClient adapter
        runtime/            Sidecar runtime port publication
        security/           Sidecar token authentication filter
      interfaces/rest/      Local REST API for the desktop frontend
    src/test/java/dev/orbit/
      application/service/
      infrastructure/
        curl/
        filesystem/
        http/
        runtime/
      interfaces/rest/
  frontend/
    package.json
    playwright.config.ts
    scripts/
      prepare-sidecar.mjs   Builds and stages backend JAR for Tauri resources
    index.html
    src/
      App.tsx               Workbench UI, collections/folders, response viewer, history, backend availability state
      api.ts                Frontend API client, history calls, sidecar token header handling
      runtime.ts            Browser/Tauri backend runtime resolution
      types.ts              Shared frontend request/response types
      main.tsx
      styles.css
    test/
      App.test.tsx
      api.test.ts
      runtime.test.ts
    e2e/
      smoke.spec.ts
    src-tauri/
      Cargo.toml
      Cargo.lock
      tauri.conf.json
      icons/
      src/
        backend.rs          Starts, monitors, authenticates, and stops backend sidecar
        lib.rs              Tauri setup, backend_status command, lifecycle cleanup
        main.rs
```

Generated files and build outputs are intentionally ignored, including backend `target/`, frontend `dist/`, Tauri `target/`, Tauri generated metadata, staged sidecar resources, Playwright artifacts, and `node_modules`.

## Naming Rules

- Domain objects are named by product language, not technical transport names.
- Ports live under `domain/port`.
- Use cases live under `application/usecase`.
- Adapters live under `infrastructure`.
- REST controllers live under `interfaces/rest`.
- Tauri-specific runtime lifecycle code lives under `frontend/src-tauri/src`.
- Frontend runtime detection and API base URL configuration live in `frontend/src/runtime.ts` and `frontend/src/api.ts`.

## Boundary Rules

- Domain must not import Spring or Jackson.
- Application may depend on domain ports and models.
- Infrastructure may depend on application/domain and external libraries.
- Interfaces may depend on application use cases and domain records.
- Frontend should call only `/api/*`, never storage files directly.
- Tauri starts and monitors the backend process, but backend business logic remains in Spring Boot.
- Browser/dev mode must continue to work with the backend running separately.
