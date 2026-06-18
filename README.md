# Orbit

Orbit is a lightweight, local-first API client for developers who want a fast alternative to Postman-style tools without mandatory cloud accounts.

The repository is organized as a desktop app with a Spring Boot core/backend and a Tauri + React frontend. The first implementation focuses on the Phase 1 MVP: request building, variable resolution, execution, response viewing, cURL import/export, and filesystem-backed collections.

## Current Stack

- Java 17
- Spring Boot 3.5.15
- Maven project layout for the backend
- Tauri 2 + React + TypeScript frontend scaffold
- Filesystem JSON storage for Git-friendly collections

## Repository Layout

```text
backend/         Spring Boot API, request engine, storage adapters
frontend/        React desktop UI and Tauri shell
docs/            Architecture, project structure, and roadmap
```

## Backend Development

```bash
cd backend
./mvnw spring-boot:run
```

The backend defaults to `http://localhost:8080` and stores local data under `~/.orbit`.

## Frontend Development

```bash
cd frontend
pnpm install
pnpm dev
```

The frontend expects the backend at `http://localhost:8080` by default. Override with `VITE_ORBIT_API_BASE_URL` when needed.

## Phase 1 API Surface

- `POST /api/requests/execute`
- `POST /api/curl/import`
- `POST /api/curl/export`
- `GET /api/collections`
- `GET /api/collections/{id}`
- `POST /api/collections`
- `DELETE /api/collections/{id}`

## Notes

Spring Boot 3.5.15 is selected for the initial baseline because it supports Java 17 while staying on the mature 3.x line. Spring Boot 4.x can be evaluated once the MVP contract is stable.
