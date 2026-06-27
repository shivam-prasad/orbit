export type HttpVerb = "GET" | "POST" | "PUT" | "PATCH" | "DELETE";

export type BodyType = "NONE" | "JSON" | "FORM_DATA" | "X_WWW_FORM_URLENCODED" | "RAW";

export interface KeyValue {
  key: string;
  value: string;
  enabled: boolean;
}

export interface RequestBody {
  type: BodyType;
  raw: string;
  formData: KeyValue[];
}

export interface ApiRequest {
  id: string;
  name: string;
  method: HttpVerb;
  url: string;
  headers: KeyValue[];
  queryParameters: KeyValue[];
  body: RequestBody;
  folderId: string;
  environmentId?: string;
  saveToHistory?: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface CollectionFolder {
  id: string;
  name: string;
  parentFolderId: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface RequestCollection {
  id: string;
  name: string;
  folders: CollectionFolder[];
  requests: ApiRequest[];
  createdAt?: string;
  updatedAt?: string;
}

export interface RequestExecutionResult {
  resolvedUrl: string;
  method: HttpVerb;
  statusCode: number;
  headers: Record<string, string[]>;
  body: string;
  responseTimeMs: number;
  responseSizeBytes: number;
}

export interface RequestHistoryEntry {
  id: string;
  request: ApiRequest;
  executedAt: string;
  statusCode: number;
}

export interface OrbitEnvironment {
  id: string;
  name: string;
  variables: Record<string, string>;
}

export interface ApiError {
  code: string;
  message: string;
}
