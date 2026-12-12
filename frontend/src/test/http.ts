import { vi } from 'vitest';

export function jsonResponse(status: number, body?: unknown): Response {
  return new Response(body === undefined ? null : JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

export function apiError(status: number, message: string, extra: Record<string, unknown> = {}) {
  return { timestamp: '2026-12-12T00:00:00Z', status, error: 'Error', message, path: '/api/x', ...extra };
}

/** Sustituye fetch global por un mock con respuestas en orden. */
export function mockFetch(...responses: Response[]) {
  const fn = vi.fn<(input: RequestInfo | URL, init?: RequestInit) => Promise<Response>>();
  for (const r of responses) fn.mockResolvedValueOnce(r);
  vi.stubGlobal('fetch', fn);
  return fn;
}

export const money = (amount: number) => ({ amount, currency: 'USD', decimals: 2 });
