# Orbit Architecture

## Product Principles

Orbit is local-first, fast, Git-friendly, and intentionally small. The app should launch quickly, execute requests without cloud dependencies, and keep user data readable enough that developers can review changes in Git.

## System Shape

```text
React UI (Tauri WebView)
        |
        | HTTP on localhost during MVP
        v
Spring Boot API / Core Engine
        |
        +-- Application use cases
        +-- Domain models and ports
        +-- Infrastructure adapters
              +-- JDK HttpClient transport
              +-- Filesystem JSON collection storage
              +-- cURL parser/exporter
```

For Phase 1 the Tauri shell and Spring Boot process are separate during development. Packaging can later move the backend into a managed sidecar process launched by Tauri.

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

### Interfaces

REST controllers expose a local API for the React app. Controllers should remain thin: validate shape, call use cases, return DTOs/domain records.

## Storage Strategy

Phase 1 uses filesystem storage:

```text
~/.orbit/
  collections/
    collection-id/
      collection.json
```

This format is easy to diff, back up, and move into a Git repository. SQLite can be introduced later for local indexes, history, search, and high-volume metadata without replacing collection files as the source of truth.

## Variable Resolution

Variables use double braces:

```text
{{baseUrl}}
{{token}}
{{userId}}
```

Resolution happens before request execution for URL, headers, query parameters, and body fields. Missing variables fail the request before any network call is made.

## Plugin-Friendly Seams

The first plugin seams are plain Java ports:

- `HttpTransport` for alternate request engines.
- `CollectionRepository` for storage providers.
- Import/export services for new formats.
- Future `AuthProvider` and `ScriptRunner` ports for Phase 3.

Plugins should depend on domain/application contracts, not controller internals.

## Desktop Packaging Direction

Tauri is responsible for native windows, menus, app lifecycle, and eventually launching the Spring Boot sidecar. React owns the workbench UI. The Spring Boot backend remains usable independently for tests and future CLI automation.

## Security And Locality

- No mandatory account.
- No cloud sync in V1.
- No secrets sent anywhere except the target request URL selected by the user.
- CORS is limited to local development origins.
- Future secret storage should use OS-native credential stores through Tauri plugins.
