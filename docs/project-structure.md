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
        port/               Interfaces for transport, storage, IDs
      application/
        service/            Variable resolution, request preparation
        usecase/            User-facing application actions
      infrastructure/
        config/             Spring configuration and properties
        curl/               cURL import/export
        filesystem/         Local collection repository
        http/               JDK HttpClient adapter
      interfaces/rest/      Local REST API for the desktop frontend
    src/test/java/dev/orbit/
      application/service/
      infrastructure/curl/
  frontend/
    package.json
    index.html
    src/
      App.tsx
      api.ts
      types.ts
      main.tsx
      styles.css
    src-tauri/
      Cargo.toml
      tauri.conf.json
      src/main.rs
```

## Naming Rules

- Domain objects are named by product language, not technical transport names.
- Ports live under `domain/port`.
- Use cases live under `application/usecase`.
- Adapters live under `infrastructure`.
- REST controllers live under `interfaces/rest`.

## Boundary Rules

- Domain must not import Spring or Jackson.
- Application may depend on domain ports and models.
- Infrastructure may depend on application/domain and external libraries.
- Interfaces may depend on application use cases and domain records.
- Frontend should call only `/api/*`, never storage files directly.
