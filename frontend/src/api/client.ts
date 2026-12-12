import type { ApiError } from './types';

/** URL base del API. Vacía por defecto: en desarrollo Vite redirige /api al backend. */
export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '');

/** Error de una petición HTTP con el cuerpo ApiError del backend (o uno sintético). */
export class ApiRequestError extends Error {
  readonly status: number;
  readonly body: ApiError;

  constructor(body: ApiError) {
    super(body.message || body.error || `HTTP ${body.status}`);
    this.name = 'ApiRequestError';
    this.status = body.status;
    this.body = body;
  }

  get fieldErrors() {
    return this.body.errors ?? [];
  }
}

type TokenGetter = () => string | null;
type UnauthorizedHandler = () => void;

let getToken: TokenGetter = () => null;
let onUnauthorized: UnauthorizedHandler = () => {};

/** Lo configura AuthProvider: de dónde leer el token y qué hacer ante un 401. */
export function configureClient(options: { getToken: TokenGetter; onUnauthorized: UnauthorizedHandler }) {
  getToken = options.getToken;
  onUnauthorized = options.onUnauthorized;
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE';
  body?: unknown;
  query?: Record<string, string | number | undefined | null>;
  signal?: AbortSignal;
}

export function buildUrl(path: string, query?: RequestOptions['query']): string {
  const params = new URLSearchParams();
  if (query) {
    for (const [key, value] of Object.entries(query)) {
      if (value !== undefined && value !== null && value !== '') params.append(key, String(value));
    }
  }
  const qs = params.toString();
  return `${API_BASE_URL}${path}${qs ? `?${qs}` : ''}`;
}

function isApiError(value: unknown): value is ApiError {
  return typeof value === 'object' && value !== null && 'status' in value && 'message' in value;
}

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const token = getToken();
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (options.body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;

  let response: Response;
  try {
    response = await fetch(buildUrl(path, options.query), {
      method: options.method ?? 'GET',
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
      signal: options.signal,
    });
  } catch (cause) {
    if (cause instanceof DOMException && cause.name === 'AbortError') throw cause;
    throw new ApiRequestError({
      timestamp: new Date().toISOString(),
      status: 0,
      error: 'Network Error',
      message: 'Could not reach the server. Check that the backend is running.',
      path,
    });
  }

  if (response.status === 204) return undefined as T;

  const text = await response.text();
  let data: unknown = undefined;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = undefined;
    }
  }

  if (!response.ok) {
    // Un 401 con token significa sesión caducada o inválida. Sin token (p. ej. login fallido) no se redirige.
    if (response.status === 401 && token) onUnauthorized();
    throw new ApiRequestError(
      isApiError(data)
        ? data
        : {
            timestamp: new Date().toISOString(),
            status: response.status,
            error: response.statusText,
            message: `Request failed (HTTP ${response.status}).`,
            path,
          },
    );
  }

  return data as T;
}
