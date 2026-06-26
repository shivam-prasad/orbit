import type {
  ApiRequest,
  OrbitEnvironment,
  RequestCollection,
  RequestExecutionResult,
  RequestHistoryEntry,
} from "./types";
import { defaultBackendBaseUrl } from "./runtime";

let apiBaseUrl = defaultBackendBaseUrl();
let sidecarAuthToken = "";

export const SIDECAR_AUTH_HEADER = "X-Orbit-Sidecar-Token";

export function configureApiBaseUrl(baseUrl: string, authToken = "") {
  apiBaseUrl = baseUrl.replace(/\/$/, "");
  sidecarAuthToken = authToken;
}

async function apiRequest<T>(path: string, init?: RequestInit): Promise<T> {
  const headers = {
    "Content-Type": "application/json",
    ...(sidecarAuthToken ? { [SIDECAR_AUTH_HEADER]: sidecarAuthToken } : {}),
    ...(init?.headers ?? {}),
  };

  const response = await fetch(`${apiBaseUrl}${path}`, {
    ...init,
    headers,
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

export function executeRequest(
  request: ApiRequest,
  environment: Record<string, string>,
  saveToHistory = true,
  environmentId = "",
) {
  return apiRequest<RequestExecutionResult>("/api/requests/execute", {
    method: "POST",
    body: JSON.stringify({ request, environment, environmentId, saveToHistory }),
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

export function listRequestHistory() {
  return apiRequest<RequestHistoryEntry[]>("/api/history");
}

export function clearRequestHistory() {
  return apiRequest<void>("/api/history", {
    method: "DELETE",
  });
}

export function listEnvironments() {
  return apiRequest<OrbitEnvironment[]>("/api/environments");
}

export function saveEnvironment(environment: OrbitEnvironment) {
  return apiRequest<OrbitEnvironment>("/api/environments", {
    method: "POST",
    body: JSON.stringify(environment),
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
