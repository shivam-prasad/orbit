import { invoke } from "@tauri-apps/api/core";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { defaultBackendBaseUrl, isTauriRuntime, resolveBackendRuntime } from "../src/runtime";

vi.mock("@tauri-apps/api/core", () => ({
  invoke: vi.fn(),
}));

const invokeMock = vi.mocked(invoke);

describe("backend runtime resolution", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    delete (window as Window & { __TAURI_INTERNALS__?: unknown }).__TAURI_INTERNALS__;
  });

  it("uses the localhost backend fallback outside Tauri", async () => {
    await expect(resolveBackendRuntime()).resolves.toEqual({
      state: "running",
      baseUrl: defaultBackendBaseUrl(),
    });

    expect(isTauriRuntime()).toBe(false);
    expect(invokeMock).not.toHaveBeenCalled();
  });

  it("uses the backend manager status inside Tauri", async () => {
    Object.defineProperty(window, "__TAURI_INTERNALS__", {
      configurable: true,
      value: {},
    });
    invokeMock.mockResolvedValue({
      state: "running",
      baseUrl: "http://127.0.0.1:49152",
      authToken: "sidecar-token",
    });

    await expect(resolveBackendRuntime()).resolves.toEqual({
      state: "running",
      baseUrl: "http://127.0.0.1:49152",
      authToken: "sidecar-token",
    });

    expect(isTauriRuntime()).toBe(true);
    expect(invokeMock).toHaveBeenCalledWith("backend_status");
  });

  it("returns a failed status when the backend manager command fails", async () => {
    Object.defineProperty(window, "__TAURI_INTERNALS__", {
      configurable: true,
      value: {},
    });
    invokeMock.mockRejectedValue(new Error("backend manager unavailable"));

    await expect(resolveBackendRuntime()).resolves.toEqual({
      state: "failed",
      message: "backend manager unavailable",
    });
  });
});
