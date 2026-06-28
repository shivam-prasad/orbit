# Orbit Architecture

## Product Principles

Orbit is local-first, fast, Git-friendly, and intentionally small. The app should launch quickly, execute requests without cloud dependencies, and keep user data readable enough that developers can review changes in Git.

## System Shape

```text
Tauri desktop shell
        |
        +-- React workbench UI
        |
        +-- Rust BackendManager
              |
              +-- starts local Java 17+
              +-- launches Spring Boot executable JAR
              +-- waits for /actuator/health
              +-- exposes backend base URL and auth token to React

React UI
        |
        | HTTP on 127.0.0.1 with X-Orbit-Sidecar-Token in Tauri
        v
Spring Boot API / Core Engine
        |
        +-- Application use cases
        +-- Domain models and ports
        +-- Infrastructure adapters
              +-- JDK HttpClient transport
              +-- Filesystem JSON collection storage
              +-- cURL parser/exporter
              +-- Runtime port publication
              +-- Sidecar authentication filter
```

The backend can still run separately with `cd backend && ./mvnw spring-boot:run` for browser development, tests, and debugging. In the native desktop build, Tauri owns the backend process lifecycle.

## Runtime Sidecar Startup Flow

1. Tauri starts and creates `BackendManager`.
2. `BackendManager` resolves the bundled backend resource `backend/orbit-backend.jar`.
3. It creates a temporary runtime port file and a per-launch random sidecar token.
4. It verifies that Java 17+ is available from `JAVA_HOME`, macOS `/usr/libexec/java_home -v 17+`, or `PATH`.
5. It starts the backend with:

```text
java -jar orbit-backend.jar
  --server.address=127.0.0.1
  --server.port=0
  --spring.main.banner-mode=off
  --orbit.runtime-port-file=<temp-port-file>
```

6. It passes the auth token through the `ORBIT_SIDECAR_AUTH_TOKEN` environment variable.
7. Spring Boot binds to a random free local port because `server.port=0`.
8. `RuntimePortPublisher` writes the selected port to the runtime port file.
9. Tauri polls the port file and checks `GET /actuator/health`.
10. When health returns `200`, Tauri reports `running`, the backend base URL, and the auth token to React.
11. React configures the API client with the sidecar base URL and token.
12. On app exit, Tauri kills the sidecar process and removes the temporary port file.

## Random Local Port Flow

The native sidecar does not use a fixed port. Tauri starts Spring Boot with `--server.port=0`, allowing the OS to choose an available port on `127.0.0.1`. The backend publishes the actual port into a temporary file supplied by `--orbit.runtime-port-file`.

This avoids conflicts with an existing development backend on `localhost:8080` or another Orbit instance.

## Readiness

Tauri treats the backend as ready only after `GET /actuator/health` returns `200`. The readiness check is intentionally unauthenticated so the sidecar manager can verify startup before the frontend begins normal API calls.

The current startup timeout is 35 seconds, with health polling every 250 milliseconds.

## Sidecar Request Authentication

When launched as a sidecar, Orbit protects local API routes with a per-launch token:

- Tauri generates a 32-byte random token and hex-encodes it.
- Tauri passes the token to Spring Boot through `ORBIT_SIDECAR_AUTH_TOKEN`.
- Spring Boot enables sidecar auth only when `orbit.sidecar-auth-token` is configured.
- `/api/**` requires `X-Orbit-Sidecar-Token`.
- `/actuator/health` remains unprotected for readiness.
- Browser/dev mode works without a token because the property is unset by default.

This prevents unrelated local processes from casually calling the Orbit backend API during a native session. It is not a substitute for OS-level process isolation; same-user local processes may still have ways to inspect runtime state.

## Sidecar Logs

The sidecar writes backend stdout, stderr, and startup diagnostics to:

```text
<Tauri app log directory>/orbit-backend.log
```

The exact path is exposed to the frontend through the Tauri `backend_status` command and included in startup error messages. On macOS this is typically under the user's Library logs area for the app, but callers should use the reported path instead of assuming a platform-specific location.

## Backend Layers

### Domain

The domain owns stable concepts:

- `ApiRequest`
- `RequestBody`
- `RequestCollection`
- `CollectionFolder`
- `Environment`
- `RequestExecutionResult`
- `PreparedRequest`

Domain code does not depend on Spring, Jackson, HTTP clients, SQLite, or Tauri.

### Application

Application services coordinate use cases:

- Resolve `{{variables}}`.
- Prepare URLs, headers, query parameters, and body payloads.
- Execute requests through a `HttpTransport` port.
- Persist collections through a `CollectionRepository` port.
- Import/export cURL through parser/exporter services.

### Infrastructure

Infrastructure implements external details:

- `JdkHttpTransport` uses Java's built-in `HttpClient`.
- `FileSystemCollectionRepository` stores one pretty-printed JSON file per collection.
- `CurlCommandParser` and `CurlCommandExporter` implement MVP cURL compatibility.
- `RuntimePortPublisher` publishes the selected sidecar port.
- `SidecarAuthenticationFilter` enforces token auth for sidecar API calls.

### Interfaces

REST controllers expose a local API for the React app. Controllers should remain thin: validate shape, call use cases, return DTOs/domain records.

## Storage Strategy

Phase 1 uses filesystem storage:

```text
~/.orbit/
  collections/
    collection-id/
      collection.json
  environments/
    default.json
  history/
    requests.json
```

Each collection is stored at:

```text
~/.orbit/collections/<collection-id>/collection.json
```

Collection and environment files are easy to diff, back up, and move into a Git repository. Collections can contain saved requests and simple one-level folders. Saved request JSON includes the request configuration plus lightweight workbench metadata such as `environmentId` and `saveToHistory` when available, allowing the frontend to restore the active environment and history preference for a saved request.

Environments store variable key/value pairs as simple JSON and include a default environment for MVP use. Request history is kept as a local JSON file capped to the latest 50 executions. The request builder sends a `saveToHistory` flag with each execution; when the user disables "Save to history", the backend executes the request without recording it. SQLite can be introduced later for local indexes, richer history, search, and high-volume metadata without replacing collection files as the source of truth.

## Variable Resolution

Variables use double braces:

```text
{{baseUrl}}
{{token}}
{{userId}}
```

Resolution happens before request execution for URL, headers, query parameters, and body fields. The frontend sends the active environment variables with each request, and the backend can also resolve variables from a persisted `environmentId`. Missing variables fail the request before any network call is made.

## Plugin-Friendly Seams

The first plugin seams are plain Java ports:

- `HttpTransport` for alternate request engines.
- `CollectionRepository` for storage providers.
- Import/export services for new formats.
- Future `AuthProvider` and `ScriptRunner` ports for Phase 3.

Plugins should depend on domain/application contracts, not controller internals.

## Current Limitations

- Native sidecar runtime requires Java 17+ installed locally.
- Orbit does not bundle a JRE yet.
- The sidecar backend is a Spring Boot JAR, not a native binary.
- Sidecar auth protects `/api/**` from casual local access, but it is not a hard sandbox against same-user local process inspection.
- Request history stores executed request URLs, headers, and bodies as plain local JSON with no secret redaction yet; users can disable "Save to history" per execution.
- Environment values are stored as plain local JSON with no secret redaction or OS credential-store integration yet.
- Collection folders are currently one level deep.
- Collection and folder rename, delete, and drag-drop organization are not implemented yet.
- Tauri packaging is verified locally but not yet covered by CI.
- Secret storage is not yet backed by OS credential stores.
- Collections, environments, and request history are filesystem JSON only; SQLite indexing and richer history are future work.
