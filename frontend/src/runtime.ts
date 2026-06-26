import { invoke } from "@tauri-apps/api/core";

export type BackendRuntimeState = "starting" | "running" | "failed";

export interface BackendRuntimeStatus {
  state: BackendRuntimeState;
  baseUrl?: string;
  message?: string;
  logPath?: string;
  authToken?: string;
}

export function defaultBackendBaseUrl() {
  return import.meta.env.VITE_ORBIT_API_BASE_URL ?? "http://localhost:8080";
}

export function isTauriRuntime() {
  return typeof window !== "undefined" && "__TAURI_INTERNALS__" in window;
}

export async function resolveBackendRuntime(): Promise<BackendRuntimeStatus> {
  if (!isTauriRuntime()) {
    return { state: "running", baseUrl: defaultBackendBaseUrl() };
  }

  try {
    return await invoke<BackendRuntimeStatus>("backend_status");
  } catch (error) {
    return {
      state: "failed",
      message: error instanceof Error ? error.message : "Unable to reach the Orbit backend manager.",
    };
  }
}
