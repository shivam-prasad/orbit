import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { configureApiBaseUrl, listCollections, SIDECAR_AUTH_HEADER } from "../src/api";

describe("API client runtime configuration", () => {
  beforeEach(() => {
    configureApiBaseUrl("http://localhost:8080");
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("does not require a sidecar token in browser/dev fallback mode", async () => {
    const fetchMock = mockFetch([]);

    await listCollections();

    expect(fetchMock).toHaveBeenCalledWith(
      "http://localhost:8080/api/collections",
      expect.objectContaining({
        headers: expect.not.objectContaining({
          [SIDECAR_AUTH_HEADER]: expect.any(String),
        }),
      }),
    );
  });

  it("attaches the sidecar token when one is provided by Tauri", async () => {
    const fetchMock = mockFetch([]);
    configureApiBaseUrl("http://127.0.0.1:49152", "sidecar-token");

    await listCollections();

    expect(fetchMock).toHaveBeenCalledWith(
      "http://127.0.0.1:49152/api/collections",
      expect.objectContaining({
        headers: expect.objectContaining({
          [SIDECAR_AUTH_HEADER]: "sidecar-token",
        }),
      }),
    );
  });
});

function mockFetch(body: unknown) {
  const fetchMock = vi.fn().mockResolvedValue({
    ok: true,
    status: 200,
    json: async () => body,
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}
