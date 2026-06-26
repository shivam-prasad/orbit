import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  clearRequestHistory,
  configureApiBaseUrl,
  executeRequest,
  listEnvironments,
  listCollections,
  listRequestHistory,
  saveEnvironment,
  SIDECAR_AUTH_HEADER,
} from "../src/api";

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

  it("lists and clears request history through the backend API", async () => {
    const fetchMock = mockFetch([]);

    await listRequestHistory();
    await clearRequestHistory();

    expect(fetchMock).toHaveBeenNthCalledWith(
      1,
      "http://localhost:8080/api/history",
      expect.objectContaining({
        headers: expect.any(Object),
      }),
    );
    expect(fetchMock).toHaveBeenNthCalledWith(
      2,
      "http://localhost:8080/api/history",
      expect.objectContaining({
        method: "DELETE",
      }),
    );
  });

  it("sends saveToHistory false and environment id when request history is disabled", async () => {
    const fetchMock = mockFetch({
      resolvedUrl: "https://api.example.com",
      method: "GET",
      statusCode: 200,
      headers: {},
      body: "{}",
      responseTimeMs: 1,
      responseSizeBytes: 2,
    });

    await executeRequest(
      {
        id: "req_one",
        name: "One",
        method: "GET",
        url: "https://api.example.com",
        headers: [],
        queryParameters: [],
        body: { type: "NONE", raw: "", formData: [] },
        folderId: "",
      },
      {},
      false,
      "default",
    );

    expect(fetchMock).toHaveBeenCalledWith(
      "http://localhost:8080/api/requests/execute",
      expect.objectContaining({
        method: "POST",
        body: expect.stringContaining('"saveToHistory":false'),
      }),
    );
    expect(fetchMock).toHaveBeenCalledWith(
      "http://localhost:8080/api/requests/execute",
      expect.objectContaining({
        body: expect.stringContaining('"environmentId":"default"'),
      }),
    );
  });

  it("lists and saves environments through the backend API", async () => {
    const fetchMock = mockFetch([{ id: "default", name: "Default", variables: { baseUrl: "https://api.example.com" } }]);

    await listEnvironments();
    await saveEnvironment({
      id: "default",
      name: "Default",
      variables: { baseUrl: "https://api.example.com" },
    });

    expect(fetchMock).toHaveBeenNthCalledWith(
      1,
      "http://localhost:8080/api/environments",
      expect.objectContaining({
        headers: expect.any(Object),
      }),
    );
    expect(fetchMock).toHaveBeenNthCalledWith(
      2,
      "http://localhost:8080/api/environments",
      expect.objectContaining({
        method: "POST",
        body: expect.stringContaining('"baseUrl":"https://api.example.com"'),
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
