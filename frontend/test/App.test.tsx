import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { invoke } from "@tauri-apps/api/core";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import App from "../src/App";
import {
  clearRequestHistory,
  configureApiBaseUrl,
  executeRequest,
  exportCurl,
  importCurl,
  listEnvironments,
  listRequestHistory,
  listCollections,
  saveCollection,
  saveEnvironment,
} from "../src/api";
import type {
  ApiRequest,
  OrbitEnvironment,
  RequestCollection,
  RequestExecutionResult,
  RequestHistoryEntry,
} from "../src/types";

vi.mock("@tauri-apps/api/core", () => ({
  invoke: vi.fn(),
}));

vi.mock("../src/api", () => ({
  clearRequestHistory: vi.fn(),
  configureApiBaseUrl: vi.fn(),
  executeRequest: vi.fn(),
  exportCurl: vi.fn(),
  importCurl: vi.fn(),
  listEnvironments: vi.fn(),
  listRequestHistory: vi.fn(),
  listCollections: vi.fn(),
  saveCollection: vi.fn(),
  saveEnvironment: vi.fn(),
}));

const invokeMock = vi.mocked(invoke);
const clearRequestHistoryMock = vi.mocked(clearRequestHistory);
const configureApiBaseUrlMock = vi.mocked(configureApiBaseUrl);
const executeRequestMock = vi.mocked(executeRequest);
const exportCurlMock = vi.mocked(exportCurl);
const importCurlMock = vi.mocked(importCurl);
const listEnvironmentsMock = vi.mocked(listEnvironments);
const listRequestHistoryMock = vi.mocked(listRequestHistory);
const listCollectionsMock = vi.mocked(listCollections);
const saveCollectionMock = vi.mocked(saveCollection);
const saveEnvironmentMock = vi.mocked(saveEnvironment);

describe("App", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    delete (window as Window & { __TAURI_INTERNALS__?: unknown }).__TAURI_INTERNALS__;
    listCollectionsMock.mockResolvedValue([]);
    listEnvironmentsMock.mockResolvedValue([sampleEnvironment()]);
    listRequestHistoryMock.mockResolvedValue([]);
    saveCollectionMock.mockImplementation(async (collection) => collection);
    saveEnvironmentMock.mockImplementation(async (environment) => environment);
    clearRequestHistoryMock.mockResolvedValue(undefined);
  });

  it("renders request builder sections", async () => {
    render(<App />);

    expect(screen.getByRole("heading", { name: "Orbit" })).toBeInTheDocument();
    expect(screen.getByLabelText("HTTP method")).toBeInTheDocument();
    expect(screen.getByLabelText("Request URL")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "params" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "headers" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "body" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "environment" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "curl" })).toBeInTheDocument();
    expect(screen.getByLabelText("Save to history")).toBeChecked();
    expect(screen.getByText("History is stored locally in plaintext. Avoid saving sensitive tokens or secrets.")).toBeInTheDocument();
    expect(await screen.findByText("Scratch")).toBeInTheDocument();
  });

  it("allows method, URL, body, and header inputs to be edited", async () => {
    const user = userEvent.setup();
    render(<App />);

    await user.selectOptions(screen.getByLabelText("HTTP method"), "POST");
    await user.clear(screen.getByLabelText("Request URL"));
    await user.type(screen.getByLabelText("Request URL"), "https://api.example.com/users");

    await user.click(screen.getByRole("button", { name: "headers" }));
    await user.type(screen.getByPlaceholderText("Header"), "Authorization");
    await user.type(screen.getByPlaceholderText("Value"), "Bearer token");

    await user.click(screen.getByRole("button", { name: "body" }));
    await user.click(screen.getByRole("button", { name: "json" }));
    fireEvent.change(screen.getByLabelText("Request body"), { target: { value: '{"name":"Ada"}' } });

    expect(screen.getByLabelText<HTMLSelectElement>("HTTP method")).toHaveValue("POST");
    expect(screen.getByLabelText("Request URL")).toHaveValue("https://api.example.com/users");
    expect(screen.getByLabelText("Request body")).toHaveValue('{"name":"Ada"}');

    await user.click(screen.getByRole("button", { name: "headers" }));
    expect(screen.getByDisplayValue("Authorization")).toBeInTheDocument();
    expect(screen.getByDisplayValue("Bearer token")).toBeInTheDocument();
  });

  it("renders collection list from mocked API data", async () => {
    listCollectionsMock.mockResolvedValue([sampleCollection()]);

    render(<App />);

    expect(await screen.findByText("Saved APIs")).toBeInTheDocument();
    expect(screen.getAllByText("Users").length).toBeGreaterThan(0);
    expect(screen.getByRole("button", { name: /GET List Users/ })).toBeInTheDocument();
  });

  it("save collection flow calls the correct API", async () => {
    const user = userEvent.setup();
    const collection = sampleCollection();
    listCollectionsMock.mockResolvedValue([collection]);
    saveCollectionMock.mockResolvedValue(collection);

    render(<App />);

    await screen.findByText("Saved APIs");
    await user.click(screen.getByTitle("Save request"));

    await waitFor(() => expect(saveCollectionMock).toHaveBeenCalledTimes(1));
    expect(saveCollectionMock).toHaveBeenCalledWith(
      expect.objectContaining({
        id: "col_saved",
        name: "Saved APIs",
        requests: expect.arrayContaining([
          expect.objectContaining({
            method: "GET",
            url: "https://httpbin.org/get",
            environmentId: "default",
            saveToHistory: true,
          }),
        ]),
      }),
    );
  });

  it("creates a named collection", async () => {
    const user = userEvent.setup();

    render(<App />);

    expect(await screen.findByText("Scratch")).toBeInTheDocument();
    await user.type(screen.getByLabelText("New collection name"), "Payments");
    await user.click(screen.getByTitle("Create collection"));

    await waitFor(() =>
      expect(saveCollectionMock).toHaveBeenCalledWith(
        expect.objectContaining({
          name: "Payments",
          folders: [],
          requests: [],
        }),
      ),
    );
  });

  it("creates a folder inside the active collection", async () => {
    const user = userEvent.setup();
    listCollectionsMock.mockResolvedValue([sampleCollection()]);

    render(<App />);

    await screen.findByText("Saved APIs");
    await user.type(screen.getByLabelText("New folder name"), "Auth");
    await user.click(screen.getByTitle("Create folder"));

    await waitFor(() =>
      expect(saveCollectionMock).toHaveBeenCalledWith(
        expect.objectContaining({
          id: "col_saved",
          folders: expect.arrayContaining([
            expect.objectContaining({ name: "Auth" }),
          ]),
        }),
      ),
    );
  });

  it("execute request flow displays status, body, and headers", async () => {
    const user = userEvent.setup();
    executeRequestMock.mockResolvedValue(sampleExecutionResult());

    render(<App />);

    await user.click(screen.getByRole("button", { name: "Send" }));

    expect(await screen.findByText("201")).toBeInTheDocument();
    expect(screen.getByText("42 ms")).toBeInTheDocument();
    expect(screen.getByText("11 B")).toBeInTheDocument();
    expect(screen.getByText(/"ok": true/)).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Headers" }));
    expect(screen.getByText("content-type")).toBeInTheDocument();
    expect(screen.getByText("application/json")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Raw" }));
    expect(screen.getByLabelText("Raw response")).toHaveTextContent('{"ok":true}');
    expect(executeRequestMock).toHaveBeenCalledWith(
      expect.objectContaining({ method: "GET", url: "https://httpbin.org/get" }),
      expect.objectContaining({ baseUrl: "https://httpbin.org" }),
      true,
      "default",
    );
  });

  it("does not refresh history after send when save to history is disabled", async () => {
    const user = userEvent.setup();
    executeRequestMock.mockResolvedValue(sampleExecutionResult());

    render(<App />);

    expect(await screen.findByText("Scratch")).toBeInTheDocument();
    listRequestHistoryMock.mockClear();

    await user.click(screen.getByLabelText("Save to history"));
    await user.click(screen.getByRole("button", { name: "Send" }));

    await waitFor(() =>
      expect(executeRequestMock).toHaveBeenCalledWith(
        expect.objectContaining({ method: "GET", url: "https://httpbin.org/get" }),
        expect.objectContaining({ baseUrl: "https://httpbin.org" }),
        false,
        "default",
      ),
    );
    expect(listRequestHistoryMock).not.toHaveBeenCalled();
  });

  it("allows environment variables to be edited and saved", async () => {
    const user = userEvent.setup();

    render(<App />);

    await user.click(screen.getByRole("button", { name: "environment" }));
    expect(await screen.findByLabelText("Active environment")).toHaveValue("default");
    expect(screen.getByText("Environment values are stored locally in plaintext. Avoid saving sensitive tokens or secrets.")).toBeInTheDocument();

    const variableInputs = screen.getAllByPlaceholderText("variable");
    const valueInputs = screen.getAllByPlaceholderText("value");
    await user.type(variableInputs[variableInputs.length - 1], "token");
    await user.type(valueInputs[valueInputs.length - 1], "secret");
    await user.click(screen.getByRole("button", { name: "Save variables" }));

    await waitFor(() =>
      expect(saveEnvironmentMock).toHaveBeenCalledWith({
        id: "default",
        name: "Default",
        variables: {
          baseUrl: "https://httpbin.org",
          token: "secret",
        },
      }),
    );
  });

  it("falls back to raw text when the response body is not JSON", async () => {
    const user = userEvent.setup();
    executeRequestMock.mockResolvedValue({
      ...sampleExecutionResult(),
      headers: { "content-type": ["text/plain"] },
      body: "plain response",
      responseSizeBytes: 14,
    });

    render(<App />);

    await user.click(screen.getByRole("button", { name: "Send" }));

    expect(await screen.findByLabelText("Response body")).toHaveTextContent("plain response");
  });

  it("displays a meaningful API error message", async () => {
    const user = userEvent.setup();
    executeRequestMock.mockRejectedValue(new Error("Missing environment variable(s): token"));

    render(<App />);

    await user.click(screen.getByRole("button", { name: "Send" }));

    expect(await screen.findAllByText("Missing environment variable(s): token")).not.toHaveLength(0);
  });

  it("renders request history and restores a selected request", async () => {
    const user = userEvent.setup();
    listRequestHistoryMock.mockResolvedValue([sampleHistoryEntry()]);

    render(<App />);

    await user.click(await screen.findByRole("button", { name: /POST Create User/ }));

    expect(screen.getByLabelText<HTMLSelectElement>("HTTP method")).toHaveValue("POST");
    expect(screen.getByLabelText("Request URL")).toHaveValue("https://api.example.com/users");

    await user.click(screen.getByRole("button", { name: "headers" }));
    expect(screen.getByDisplayValue("Authorization")).toBeInTheDocument();
    expect(screen.getByDisplayValue("Bearer secret")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "body" }));
    expect(screen.getByLabelText("Request body")).toHaveValue('{"name":"Ada"}');
  });

  it("restores a saved request with folder, environment, and history preference", async () => {
    const user = userEvent.setup();
    listCollectionsMock.mockResolvedValue([sampleCollection()]);
    listEnvironmentsMock.mockResolvedValue([
      sampleEnvironment(),
      { id: "local", name: "Local", variables: { baseUrl: "http://127.0.0.1:8080" } },
    ]);

    render(<App />);

    await user.click(await screen.findByRole("button", { name: /GET List Users/ }));

    expect(screen.getByLabelText<HTMLSelectElement>("HTTP method")).toHaveValue("GET");
    expect(screen.getByLabelText("Request URL")).toHaveValue("https://api.example.com/users");
    expect(screen.getByLabelText("Request folder")).toHaveValue("fld_users");
    expect(screen.getByLabelText("Save to history")).not.toBeChecked();

    await user.click(screen.getByRole("button", { name: "environment" }));
    expect(screen.getByLabelText("Active environment")).toHaveValue("local");

    await user.click(screen.getByRole("button", { name: "headers" }));
    expect(screen.getByDisplayValue("Accept")).toBeInTheDocument();
    expect(screen.getByDisplayValue("application/json")).toBeInTheDocument();
  });

  it("clears request history", async () => {
    const user = userEvent.setup();
    listRequestHistoryMock.mockResolvedValue([sampleHistoryEntry()]);

    render(<App />);

    expect(await screen.findByRole("button", { name: /POST Create User/ })).toBeInTheDocument();

    await user.click(screen.getByTitle("Clear history"));

    await waitFor(() => expect(clearRequestHistoryMock).toHaveBeenCalledTimes(1));
    expect(screen.getByText("No history yet")).toBeInTheDocument();
  });

  it("displays a meaningful sidecar startup failure message", async () => {
    Object.defineProperty(window, "__TAURI_INTERNALS__", {
      configurable: true,
      value: {},
    });
    invokeMock.mockResolvedValue({
      state: "failed",
      message: "Java was not found. Orbit requires Java 17 or newer to start the local backend.",
      logPath: "/Users/dev/Library/Logs/dev.orbit.desktop/orbit-backend.log",
    });

    render(<App />);

    expect(await screen.findAllByText(/Java was not found/)).not.toHaveLength(0);
    expect(screen.getAllByText(/orbit-backend\.log/)).not.toHaveLength(0);
    expect(listCollectionsMock).not.toHaveBeenCalled();
  });

  it("configures the API client with the sidecar token from Tauri", async () => {
    Object.defineProperty(window, "__TAURI_INTERNALS__", {
      configurable: true,
      value: {},
    });
    invokeMock.mockResolvedValue({
      state: "running",
      baseUrl: "http://127.0.0.1:49152",
      authToken: "sidecar-token",
    });

    render(<App />);

    await waitFor(() =>
      expect(configureApiBaseUrlMock).toHaveBeenCalledWith("http://127.0.0.1:49152", "sidecar-token"),
    );
    expect(listCollectionsMock).toHaveBeenCalled();
  });

  it("cURL import populates request fields", async () => {
    const user = userEvent.setup();
    importCurlMock.mockResolvedValue({
      ...sampleRequest(),
      id: "req_imported",
      name: "POST Imported User",
      method: "POST",
      url: "https://api.example.com/users",
      body: { type: "JSON", raw: '{"name":"Ada"}', formData: [] },
    });

    render(<App />);

    await user.click(screen.getByRole("button", { name: "curl" }));
    await user.type(screen.getByLabelText("cURL command"), "curl -X POST https://api.example.com/users");
    await user.click(screen.getByRole("button", { name: "Import" }));

    await waitFor(() => expect(importCurlMock).toHaveBeenCalledWith("curl -X POST https://api.example.com/users"));
    expect(screen.getByLabelText("Request name")).toHaveValue("POST Imported User");
    expect(screen.getByLabelText<HTMLSelectElement>("HTTP method")).toHaveValue("POST");
    expect(screen.getByLabelText("Request URL")).toHaveValue("https://api.example.com/users");
  });

  it("cURL export displays generated command", async () => {
    const user = userEvent.setup();
    exportCurlMock.mockResolvedValue("curl --request GET 'https://httpbin.org/get'");

    render(<App />);

    await user.click(screen.getByTitle("Export cURL"));

    const editor = await screen.findByLabelText("cURL command");
    expect(editor).toHaveValue("curl --request GET 'https://httpbin.org/get'");
    expect(exportCurlMock).toHaveBeenCalledWith(
      expect.objectContaining({ method: "GET", url: "https://httpbin.org/get" }),
    );
  });
});

function sampleCollection(): RequestCollection {
  return {
    id: "col_saved",
    name: "Saved APIs",
    folders: [{ id: "fld_users", name: "Users", parentFolderId: "" }],
    requests: [{ ...sampleRequest(), folderId: "fld_users" }],
  };
}

function sampleRequest(): ApiRequest {
  return {
    id: "req_list_users",
    name: "List Users",
    method: "GET",
    url: "https://api.example.com/users",
    headers: [{ key: "Accept", value: "application/json", enabled: true }],
    queryParameters: [{ key: "active", value: "true", enabled: true }],
    body: { type: "NONE", raw: "", formData: [] },
    folderId: "",
    environmentId: "local",
    saveToHistory: false,
  };
}

function sampleExecutionResult(): RequestExecutionResult {
  return {
    resolvedUrl: "https://httpbin.org/get",
    method: "GET",
    statusCode: 201,
    headers: { "content-type": ["application/json"] },
    body: '{"ok":true}',
    responseTimeMs: 42,
    responseSizeBytes: 11,
  };
}

function sampleEnvironment(): OrbitEnvironment {
  return {
    id: "default",
    name: "Default",
    variables: { baseUrl: "https://httpbin.org" },
  };
}

function sampleHistoryEntry(): RequestHistoryEntry {
  return {
    id: "hist_create_user",
    executedAt: "2026-06-27T00:00:00Z",
    statusCode: 201,
    request: {
      id: "req_create_user",
      name: "Create User",
      method: "POST",
      url: "https://api.example.com/users",
      headers: [{ key: "Authorization", value: "Bearer secret", enabled: true }],
      queryParameters: [{ key: "active", value: "true", enabled: true }],
      body: { type: "JSON", raw: '{"name":"Ada"}', formData: [] },
      folderId: "",
    },
  };
}
