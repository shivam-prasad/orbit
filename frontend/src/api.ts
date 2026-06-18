import type { ApiRequest, RequestCollection, RequestExecutionResult } from "./types";

const API_BASE_URL = import.meta.env.VITE_ORBIT_API_BASE_URL ?? "http://localhost:8080";

async function apiRequest<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers: {
      "Content-Type": "application/json",
      ...(init?.headers ?? {}),
    },
  });

  if (!response.ok) {
    const text = await response.text();
    let message = text;
    try {
      const parsed = JSON.parse(text) as { message?: string };
      message = parsed.message ?? text;
    } catch {
      message = text;
    }
    throw new Error(message || response.statusText);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return (await response.json()) as T;
}

export function executeRequest(request: ApiRequest, environment: Record<string, string>) {
  return apiRequest<RequestExecutionResult>("/api/requests/execute", {
    method: "POST",
    body: JSON.stringify({ request, environment }),
  });
}

export function listCollections() {
  return apiRequest<RequestCollection[]>("/api/collections");
}

export function saveCollection(collection: RequestCollection) {
  return apiRequest<RequestCollection>("/api/collections", {
    method: "POST",
    body: JSON.stringify(collection),
  });
}

export function importCurl(command: string) {
  return apiRequest<ApiRequest>("/api/curl/import", {
    method: "POST",
    body: JSON.stringify({ command }),
  });
}

export async function exportCurl(request: ApiRequest) {
  const response = await apiRequest<{ command: string }>("/api/curl/export", {
    method: "POST",
    body: JSON.stringify(request),
  });
  return response.command;
}
