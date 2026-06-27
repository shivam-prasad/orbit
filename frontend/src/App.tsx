import { useEffect, useMemo, useState } from "react";
import {
  Braces,
  ChevronRight,
  Clock3,
  Database,
  Download,
  Folder,
  FileJson,
  FolderPlus,
  History,
  Plus,
  Save,
  Send,
  Trash2,
  Upload,
} from "lucide-react";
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
} from "./api";
import { defaultBackendBaseUrl, isTauriRuntime, resolveBackendRuntime } from "./runtime";
import type {
  ApiRequest,
  BodyType,
  CollectionFolder,
  HttpVerb,
  KeyValue,
  OrbitEnvironment,
  RequestCollection,
  RequestExecutionResult,
  RequestHistoryEntry,
} from "./types";

type RequestTab = "params" | "headers" | "body" | "environment" | "curl";
type ResponseTab = "body" | "headers" | "raw";
type BackendStatus = "starting" | "running" | "failed";

const HTTP_METHODS: HttpVerb[] = ["GET", "POST", "PUT", "PATCH", "DELETE"];
const BODY_TYPES: BodyType[] = ["NONE", "JSON", "FORM_DATA", "X_WWW_FORM_URLENCODED", "RAW"];

function makeId(prefix: string) {
  const random = globalThis.crypto?.randomUUID?.() ?? Math.random().toString(16).slice(2);
  return `${prefix}_${random.replaceAll("-", "")}`;
}

function emptyRow(): KeyValue {
  return { key: "", value: "", enabled: true };
}

function createRequest(): ApiRequest {
  const now = new Date().toISOString();
  return {
    id: makeId("req"),
    name: "Untitled Request",
    method: "GET",
    url: "https://httpbin.org/get",
    headers: [emptyRow()],
    queryParameters: [emptyRow()],
    body: { type: "NONE", raw: "", formData: [emptyRow()] },
    folderId: "",
    environmentId: "",
    saveToHistory: true,
    createdAt: now,
    updatedAt: now,
  };
}

function createCollection(name = "My Collection"): RequestCollection {
  const now = new Date().toISOString();
  return {
    id: makeId("col"),
    name,
    folders: [],
    requests: [],
    createdAt: now,
    updatedAt: now,
  };
}

function createFolder(name = "New Folder"): CollectionFolder {
  const now = new Date().toISOString();
  return {
    id: makeId("fld"),
    name,
    parentFolderId: "",
    createdAt: now,
    updatedAt: now,
  };
}

function fallbackEnvironment(): OrbitEnvironment {
  return {
    id: "default",
    name: "Default",
    variables: { baseUrl: "https://httpbin.org" },
  };
}

function rowsFromVariables(variables: Record<string, string>): KeyValue[] {
  const rows = Object.entries(variables).map(([key, value]) => ({ key, value, enabled: true }));
  return rows.length === 0 ? [emptyRow()] : [...rows, emptyRow()];
}

function variablesFromRows(rows: KeyValue[]) {
  return Object.fromEntries(
    rows
      .filter((row) => row.enabled && row.key.trim())
      .map((row) => [row.key.trim(), row.value]),
  );
}

export default function App() {
  const [collections, setCollections] = useState<RequestCollection[]>([]);
  const [activeCollectionId, setActiveCollectionId] = useState("");
  const [environments, setEnvironments] = useState<OrbitEnvironment[]>([fallbackEnvironment()]);
  const [activeEnvironmentId, setActiveEnvironmentId] = useState("default");
  const [request, setRequest] = useState<ApiRequest>(() => createRequest());
  const [activeTab, setActiveTab] = useState<RequestTab>("params");
  const [newCollectionName, setNewCollectionName] = useState("");
  const [newFolderName, setNewFolderName] = useState("");
  const [environmentRows, setEnvironmentRows] = useState<KeyValue[]>(() =>
    rowsFromVariables(fallbackEnvironment().variables),
  );
  const [history, setHistory] = useState<RequestHistoryEntry[]>([]);
  const [response, setResponse] = useState<RequestExecutionResult | null>(null);
  const [activeResponseTab, setActiveResponseTab] = useState<ResponseTab>("body");
  const [saveToHistory, setSaveToHistory] = useState(true);
  const [curlCommand, setCurlCommand] = useState("");
  const [isSending, setIsSending] = useState(false);
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");
  const [backendStatus, setBackendStatus] = useState<BackendStatus>(() =>
    isTauriRuntime() ? "starting" : "running",
  );
  const [backendMessage, setBackendMessage] = useState(() =>
    isTauriRuntime() ? "Starting local Orbit backend." : "",
  );
  const [backendLogPath, setBackendLogPath] = useState("");

  const activeCollection = collections.find((collection) => collection.id === activeCollectionId) ?? null;
  const activeEnvironment =
    environments.find((environment) => environment.id === activeEnvironmentId) ?? fallbackEnvironment();

  const environment = useMemo(
    () => variablesFromRows(environmentRows),
    [environmentRows],
  );

  const formattedResponseBody = useMemo(() => {
    if (!response?.body) {
      return "";
    }
    try {
      return JSON.stringify(JSON.parse(response.body), null, 2);
    } catch {
      return response.body;
    }
  }, [response]);

  useEffect(() => {
    let cancelled = false;

    async function initialize() {
      try {
        const status = await resolveBackendRuntime();
        if (cancelled) {
          return;
        }

        setBackendStatus(status.state);
        setBackendMessage(status.message ?? "");
        setBackendLogPath(status.logPath ?? "");

        if (status.state !== "running") {
          throw new Error(formatBackendFailure(status.message, status.logPath));
        }

        configureApiBaseUrl(status.baseUrl ?? defaultBackendBaseUrl(), status.authToken);
        const [items, historyItems, environmentItems] = await Promise.all([
          listCollections(),
          listRequestHistory().catch(() => [] as RequestHistoryEntry[]),
          listEnvironments().catch(() => [fallbackEnvironment()]),
        ]);

        if (cancelled) {
          return;
        }
        setCollections(items);
        setHistory(historyItems);
        setEnvironments(environmentItems);
        const nextEnvironment = environmentItems[0] ?? fallbackEnvironment();
        setActiveEnvironmentId(nextEnvironment.id);
        setEnvironmentRows(rowsFromVariables(nextEnvironment.variables));
        if (items[0]) {
          setActiveCollectionId(items[0].id);
        }
      } catch (exception) {
        if (cancelled) {
          return;
        }
        setBackendStatus("failed");
        setError(exception instanceof Error ? exception.message : "Unable to reach Orbit backend.");
      }
    }

    void initialize();

    return () => {
      cancelled = true;
    };
  }, []);

  async function runRequest() {
    setIsSending(true);
    setError("");
    setNotice("");
    const requestForExecution = {
      ...request,
      environmentId: activeEnvironmentId,
      saveToHistory,
    };
    try {
      const result = await executeRequest(requestForExecution, environment, saveToHistory, activeEnvironmentId);
      setResponse(result);
      setActiveResponseTab("body");
      if (saveToHistory) {
        refreshHistory();
      } else {
        setNotice("Sent");
      }
    } catch (exception) {
      setResponse(null);
      setError(exception instanceof Error ? exception.message : "Request failed.");
    } finally {
      setIsSending(false);
    }
  }

  async function persistRequest() {
    setError("");
    setNotice("");
    const collection = activeCollection ?? createCollection();
    const existingIndex = collection.requests.findIndex((item) => item.id === request.id);
    const nextRequests = [...collection.requests];
    const nextRequest = {
      ...request,
      environmentId: activeEnvironmentId,
      saveToHistory,
      updatedAt: new Date().toISOString(),
    };

    if (existingIndex >= 0) {
      nextRequests[existingIndex] = nextRequest;
    } else {
      nextRequests.push(nextRequest);
    }

    try {
      const saved = await saveCollection({ ...collection, requests: nextRequests });
      setCollections((current) => [saved, ...current.filter((item) => item.id !== saved.id)]);
      setActiveCollectionId(saved.id);
      setRequest(nextRequest);
      setNotice("Saved");
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Unable to save request.");
    }
  }

  async function createBlankCollection() {
    setError("");
    setNotice("");
    const name = newCollectionName.trim() || "Untitled Collection";
    try {
      const saved = await saveCollection(createCollection(name));
      setCollections((current) => [saved, ...current.filter((item) => item.id !== saved.id)]);
      setActiveCollectionId(saved.id);
      setNewCollectionName("");
      setNotice("Collection created");
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Unable to create collection.");
    }
  }

  async function createFolderInCollection() {
    setError("");
    setNotice("");
    if (!activeCollection) {
      setError("Select a collection before creating a folder.");
      return;
    }
    const folder = createFolder(newFolderName.trim() || "Untitled Folder");

    try {
      const saved = await saveCollection({ ...activeCollection, folders: [...activeCollection.folders, folder] });
      setCollections((current) => [saved, ...current.filter((item) => item.id !== saved.id)]);
      setActiveCollectionId(saved.id);
      setNewFolderName("");
      setNotice("Folder created");
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Unable to create folder.");
    }
  }

  async function handleImportCurl() {
    setError("");
    setNotice("");
    try {
      const imported = await importCurl(curlCommand);
      setRequest(imported);
      setActiveTab("params");
      setNotice("Imported");
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Unable to import cURL.");
    }
  }

  async function handleExportCurl() {
    setError("");
    setNotice("");
    try {
      setCurlCommand(await exportCurl(request));
      setActiveTab("curl");
      setNotice("Exported");
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Unable to export cURL.");
    }
  }

  async function handleClearHistory() {
    setError("");
    setNotice("");
    try {
      await clearRequestHistory();
      setHistory([]);
      setNotice("History cleared");
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Unable to clear history.");
    }
  }

  async function handleSaveEnvironment() {
    setError("");
    setNotice("");
    try {
      const saved = await saveEnvironment({
        id: activeEnvironment.id,
        name: activeEnvironment.name || "Default",
        variables: environment,
      });
      setEnvironments((current) => [saved, ...current.filter((item) => item.id !== saved.id)]);
      setActiveEnvironmentId(saved.id);
      setEnvironmentRows(rowsFromVariables(saved.variables));
      setNotice("Environment saved");
    } catch (exception) {
      setError(exception instanceof Error ? exception.message : "Unable to save environment.");
    }
  }

  function activateEnvironment(environmentId: string) {
    const nextEnvironment = environments.find((item) => item.id === environmentId) ?? fallbackEnvironment();
    setActiveEnvironmentId(nextEnvironment.id);
    setEnvironmentRows(rowsFromVariables(nextEnvironment.variables));
  }

  function restoreHistoryEntry(entry: RequestHistoryEntry) {
    restoreRequest(entry.request, undefined, "Restored from history");
  }

  function restoreSavedRequest(savedRequest: ApiRequest, collectionId: string) {
    restoreRequest(savedRequest, collectionId, "Restored saved request");
  }

  function restoreRequest(savedRequest: ApiRequest, collectionId: string | undefined, message: string) {
    if (collectionId !== undefined) {
      setActiveCollectionId(collectionId);
    }
    setRequest(savedRequest);
    if (savedRequest.environmentId) {
      activateEnvironment(savedRequest.environmentId);
    }
    setSaveToHistory(savedRequest.saveToHistory ?? true);
    setResponse(null);
    setActiveTab("params");
    setNotice(message);
    setError("");
  }

  function refreshHistory() {
    listRequestHistory()
      .then(setHistory)
      .catch(() => {
        setNotice("Sent");
      });
  }

  function updateRequest(patch: Partial<ApiRequest>) {
    setRequest((current) => ({ ...current, ...patch }));
  }

  function updateBody(patch: Partial<ApiRequest["body"]>) {
    setRequest((current) => ({ ...current, body: { ...current.body, ...patch } }));
  }

  return (
    <main className="app-shell">
      <aside className="sidebar">
        <div className="brand-row">
          <div className="brand-mark">
            <Database size={18} />
          </div>
          <div>
            <h1>Orbit</h1>
            <span>Local API Client</span>
          </div>
        </div>

        <div className="sidebar-actions">
          <button
            type="button"
            className="icon-button"
            title="New request"
            onClick={() => {
              setRequest(createRequest());
              setSaveToHistory(true);
              setResponse(null);
            }}
          >
            <Plus size={17} />
          </button>
        </div>

        <div className="collection-create">
          <div className="quick-create-row">
            <input
              value={newCollectionName}
              onChange={(event) => setNewCollectionName(event.target.value)}
              placeholder="Collection name"
              aria-label="New collection name"
            />
            <button type="button" className="icon-button" title="Create collection" onClick={createBlankCollection}>
              <Database size={17} />
            </button>
          </div>
          <div className="quick-create-row">
            <input
              value={newFolderName}
              onChange={(event) => setNewFolderName(event.target.value)}
              placeholder="Folder name"
              aria-label="New folder name"
              disabled={!activeCollection}
            />
            <button
              type="button"
              className="icon-button"
              title="Create folder"
              onClick={createFolderInCollection}
              disabled={!activeCollection}
            >
              <FolderPlus size={17} />
            </button>
          </div>
        </div>

        {!activeCollection && (
          <div className="sidebar-hint">
            Create or select a collection before adding folders.
          </div>
        )}

        <div className="collection-list">
          {collections.length === 0 ? (
            <button type="button" className="collection-item active" onClick={() => setActiveCollectionId("")}>
              <ChevronRight size={15} />
              Scratch
            </button>
          ) : (
            collections.map((collection) => {
              const rootRequests = collection.requests.filter((item) => !item.folderId);
              const requestsByFolder = collection.folders.map((folder) => ({
                folder,
                requests: collection.requests.filter((item) => item.folderId === folder.id),
              }));

              return (
                <section className="collection-group" key={collection.id}>
                  <button
                    type="button"
                    className={`collection-item ${collection.id === activeCollectionId ? "active" : ""}`}
                    onClick={() => setActiveCollectionId(collection.id)}
                  >
                    <ChevronRight size={15} />
                    <span className="collection-title">{collection.name}</span>
                    <span className="collection-count">{collection.requests.length}</span>
                  </button>
                {requestsByFolder.map(({ folder, requests }) => (
                  <div className="folder-group" key={folder.id}>
                    <div className="folder-label">
                      <Folder size={13} />
                      <span>{folder.name}</span>
                    </div>
                    {requests.map((item) => (
                      <button
                        type="button"
                        className={`request-item nested ${item.id === request.id ? "selected" : ""}`}
                        key={item.id}
                        onClick={() => restoreSavedRequest(item, collection.id)}
                      >
                        <span className={`method-pill ${item.method.toLowerCase()}`}>{item.method}</span>
                        <span>{item.name}</span>
                      </button>
                    ))}
                  </div>
                ))}
                {rootRequests.map((item) => (
                  <button
                    type="button"
                    className={`request-item ${item.id === request.id ? "selected" : ""}`}
                    key={item.id}
                    onClick={() => restoreSavedRequest(item, collection.id)}
                  >
                    <span className={`method-pill ${item.method.toLowerCase()}`}>{item.method}</span>
                    <span>{item.name}</span>
                  </button>
                ))}
              </section>
              );
            })
          )}
        </div>

        <section className="history-panel" aria-label="Request history">
          <div className="sidebar-section-heading">
            <span>
              <History size={14} />
              History
            </span>
            <button type="button" className="icon-button quiet" title="Clear history" onClick={handleClearHistory}>
              <Trash2 size={14} />
            </button>
          </div>
          <p className="history-note">History is stored locally in plaintext. Avoid saving sensitive tokens or secrets.</p>
          <div className="history-list">
            {history.length === 0 ? (
              <div className="history-empty">No history yet</div>
            ) : (
              history.map((entry) => (
                <button
                  type="button"
                  className="history-item"
                  key={entry.id}
                  onClick={() => restoreHistoryEntry(entry)}
                >
                  <span className={`method-pill ${entry.request.method.toLowerCase()}`}>{entry.request.method}</span>
                  <span className="history-summary">
                    <strong>{entry.request.name || entry.request.url}</strong>
                    <small>{entry.request.url}</small>
                  </span>
                  <span className={entry.statusCode < 400 ? "history-status ok" : "history-status bad"}>
                    {entry.statusCode}
                  </span>
                </button>
              ))
            )}
          </div>
        </section>
      </aside>

      <section className="workspace">
        <header className="request-toolbar">
          <input
            className="request-name"
            value={request.name}
            onChange={(event) => updateRequest({ name: event.target.value })}
            aria-label="Request name"
          />
          {activeCollection && (
            <select
              className="folder-select"
              value={request.folderId}
              onChange={(event) => updateRequest({ folderId: event.target.value })}
              aria-label="Request folder"
            >
              <option value="">No folder</option>
              {activeCollection.folders.map((folder) => (
                <option key={folder.id} value={folder.id}>
                  {folder.name}
                </option>
              ))}
            </select>
          )}
          <div className="toolbar-actions">
            {backendStatus === "starting" && <span className="notice">{formatBackendFailure(backendMessage, backendLogPath)}</span>}
            {backendStatus === "failed" && backendMessage && !error && <span className="error-text">{backendMessage}</span>}
            {notice && <span className="notice">{notice}</span>}
            {error && <span className="error-text">{error}</span>}
            <button type="button" className="icon-button" title="Save request" onClick={persistRequest}>
              <Save size={17} />
            </button>
            <button type="button" className="icon-button" title="Export cURL" onClick={handleExportCurl}>
              <Download size={17} />
            </button>
          </div>
        </header>

        <div className="request-line">
          <select
            value={request.method}
            onChange={(event) => updateRequest({ method: event.target.value as HttpVerb })}
            aria-label="HTTP method"
          >
            {HTTP_METHODS.map((method) => (
              <option key={method} value={method}>
                {method}
              </option>
            ))}
          </select>
          <input
            value={request.url}
            onChange={(event) => updateRequest({ url: event.target.value })}
            placeholder="https://api.example.com/users/{{userId}}"
            aria-label="Request URL"
          />
          <button type="button" className="send-button" onClick={runRequest} disabled={isSending || backendStatus !== "running"}>
            <Send size={17} />
            {isSending ? "Sending" : "Send"}
          </button>
        </div>

        <label className="history-toggle">
          <input
            type="checkbox"
            checked={saveToHistory}
            onChange={(event) => setSaveToHistory(event.target.checked)}
          />
          <span>Save to history</span>
        </label>

        <nav className="tabs" aria-label="Request configuration">
          {(["params", "headers", "body", "environment", "curl"] as RequestTab[]).map((tab) => (
            <button
              type="button"
              className={activeTab === tab ? "active" : ""}
              key={tab}
              onClick={() => setActiveTab(tab)}
            >
              {tab}
            </button>
          ))}
        </nav>

        <section className="editor-surface">
          {activeTab === "params" && (
            <KeyValueEditor
              rows={request.queryParameters}
              onChange={(rows) => updateRequest({ queryParameters: rows })}
              keyPlaceholder="name"
              valuePlaceholder="value"
            />
          )}
          {activeTab === "headers" && (
            <KeyValueEditor
              rows={request.headers}
              onChange={(rows) => updateRequest({ headers: rows })}
              keyPlaceholder="Header"
              valuePlaceholder="Value"
            />
          )}
          {activeTab === "environment" && (
            <div className="environment-editor">
              <div className="environment-toolbar">
                <label>
                  <span>Active environment</span>
                  <select
                    value={activeEnvironmentId}
                    onChange={(event) => activateEnvironment(event.target.value)}
                    aria-label="Active environment"
                  >
                    {environments.map((environment) => (
                      <option key={environment.id} value={environment.id}>
                        {environment.name}
                      </option>
                    ))}
                  </select>
                </label>
                <button type="button" className="secondary-button" onClick={handleSaveEnvironment}>
                  <Save size={16} />
                  Save variables
                </button>
              </div>
              <KeyValueEditor
                rows={environmentRows}
                onChange={setEnvironmentRows}
                keyPlaceholder="variable"
                valuePlaceholder="value"
              />
              <p className="environment-note">
                Environment values are stored locally in plaintext. Avoid saving sensitive tokens or secrets.
              </p>
            </div>
          )}
          {activeTab === "body" && (
            <div className="body-editor">
              <div className="segmented">
                {BODY_TYPES.map((type) => (
                  <button
                    type="button"
                    className={request.body.type === type ? "active" : ""}
                    key={type}
                    onClick={() => updateBody({ type })}
                  >
                    {bodyLabel(type)}
                  </button>
                ))}
              </div>

              {request.body.type === "JSON" || request.body.type === "RAW" ? (
                <textarea
                  className="code-input"
                  value={request.body.raw}
                  onChange={(event) => updateBody({ raw: event.target.value })}
                  spellCheck={false}
                  aria-label="Request body"
                />
              ) : request.body.type === "FORM_DATA" || request.body.type === "X_WWW_FORM_URLENCODED" ? (
                <KeyValueEditor
                  rows={request.body.formData}
                  onChange={(rows) => updateBody({ formData: rows })}
                  keyPlaceholder="field"
                  valuePlaceholder="value"
                />
              ) : (
                <div className="empty-state">
                  <FileJson size={18} />
                  <span>No body</span>
                </div>
              )}
            </div>
          )}
          {activeTab === "curl" && (
            <div className="curl-editor">
              <textarea
                className="code-input"
                value={curlCommand}
                onChange={(event) => setCurlCommand(event.target.value)}
                spellCheck={false}
                aria-label="cURL command"
              />
              <div className="curl-actions">
                <button type="button" className="secondary-button" onClick={handleImportCurl}>
                  <Upload size={16} />
                  Import
                </button>
                <button type="button" className="secondary-button" onClick={handleExportCurl}>
                  <Download size={16} />
                  Export
                </button>
              </div>
            </div>
          )}
        </section>
      </section>

      <aside className="response-panel">
        <header className="response-header">
          <div>
            <h2>Response</h2>
            {response && <span>{response.resolvedUrl}</span>}
          </div>
          {response && (
            <div className="response-metrics">
              <span className={response.statusCode < 400 ? "status-ok" : "status-bad"}>{response.statusCode}</span>
              <span>
                <Clock3 size={14} />
                {response.responseTimeMs} ms
              </span>
              <span>{formatBytes(response.responseSizeBytes)}</span>
            </div>
          )}
        </header>

        {response ? (
          <>
            <nav className="response-tabs" aria-label="Response sections">
              {(["body", "headers", "raw"] as ResponseTab[]).map((tab) => (
                <button
                  type="button"
                  className={activeResponseTab === tab ? "active" : ""}
                  key={tab}
                  onClick={() => setActiveResponseTab(tab)}
                >
                  {tab === "body" && <Braces size={15} />}
                  {responseTabLabel(tab)}
                </button>
              ))}
            </nav>
            {activeResponseTab === "body" && (
              <pre className="response-body" aria-label="Response body">
                {formattedResponseBody}
              </pre>
            )}
            {activeResponseTab === "headers" && (
              <div className="headers-list" aria-label="Response headers">
                {Object.entries(response.headers).length === 0 ? (
                  <div className="empty-state compact">No headers</div>
                ) : (
                  Object.entries(response.headers).map(([key, values]) => (
                    <div className="header-row" key={key}>
                      <strong>{key}</strong>
                      <span>{values.join(", ")}</span>
                    </div>
                  ))
                )}
              </div>
            )}
            {activeResponseTab === "raw" && (
              <pre className="response-body" aria-label="Raw response">
                {response.body}
              </pre>
            )}
          </>
        ) : error ? (
          <div className="empty-response error-response">
            <Braces size={22} />
            <span>{error}</span>
          </div>
        ) : (
          <div className="empty-response">
            <Braces size={22} />
            <span>Awaiting response</span>
          </div>
        )}
      </aside>
    </main>
  );
}

interface KeyValueEditorProps {
  rows: KeyValue[];
  onChange: (rows: KeyValue[]) => void;
  keyPlaceholder: string;
  valuePlaceholder: string;
}

function KeyValueEditor({ rows, onChange, keyPlaceholder, valuePlaceholder }: KeyValueEditorProps) {
  function updateRow(index: number, patch: Partial<KeyValue>) {
    onChange(rows.map((row, rowIndex) => (rowIndex === index ? { ...row, ...patch } : row)));
  }

  function removeRow(index: number) {
    const nextRows = rows.filter((_, rowIndex) => rowIndex !== index);
    onChange(nextRows.length > 0 ? nextRows : [emptyRow()]);
  }

  return (
    <div className="kv-editor">
      <div className="kv-heading">
        <span>On</span>
        <span>Key</span>
        <span>Value</span>
        <span />
      </div>
      {rows.map((row, index) => (
        <div className="kv-row" key={index}>
          <input
            type="checkbox"
            checked={row.enabled}
            onChange={(event) => updateRow(index, { enabled: event.target.checked })}
            aria-label="Enabled"
          />
          <input
            value={row.key}
            onChange={(event) => updateRow(index, { key: event.target.value })}
            placeholder={keyPlaceholder}
          />
          <input
            value={row.value}
            onChange={(event) => updateRow(index, { value: event.target.value })}
            placeholder={valuePlaceholder}
          />
          <button type="button" className="icon-button quiet" title="Remove row" onClick={() => removeRow(index)}>
            <Trash2 size={15} />
          </button>
        </div>
      ))}
      <button type="button" className="add-row-button" onClick={() => onChange([...rows, emptyRow()])}>
        <Plus size={15} />
        Add row
      </button>
    </div>
  );
}

function bodyLabel(type: BodyType) {
  if (type === "X_WWW_FORM_URLENCODED") {
    return "x-www-form";
  }
  if (type === "FORM_DATA") {
    return "form-data";
  }
  return type.toLowerCase();
}

function responseTabLabel(tab: ResponseTab) {
  return tab[0].toUpperCase() + tab.slice(1);
}

function formatBytes(bytes: number) {
  if (bytes < 1024) {
    return `${bytes} B`;
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function formatBackendFailure(message = "Orbit backend is unavailable.", logPath = "") {
  if (!logPath || message.includes(logPath)) {
    return message;
  }
  return `${message} Log: ${logPath}`;
}
