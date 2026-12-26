import { demoRequest } from './demo';

export class ApiError extends Error {
  constructor(message: string, public status: number) { super(message); }
}

type Body = Record<string, unknown> | FormData;

/** Offline sample-data mode (see lib/demo.ts): entered on a network-level failure, or with ?demo=1. */
let demo = typeof window !== 'undefined' && new URLSearchParams(window.location.search).has('demo');
export const isDemo = () => demo;

function demoResponse(method: string, path: string, body?: Body): Response {
  const data = demoRequest(method, path, body);
  return new Response(JSON.stringify(data ?? null), { status: 200, headers: { 'Content-Type': 'application/json' } });
}

async function request(method: string, path: string, body?: Body): Promise<Response> {
  if (demo) return demoResponse(method, path, body);
  const isForm = body instanceof FormData;
  let res: Response;
  try {
    res = await fetch('/api' + path, {
      method,
      credentials: 'include',
      headers: body && !isForm ? { 'Content-Type': 'application/json' } : undefined,
      body: body ? (isForm ? body : JSON.stringify(body)) : undefined,
    });
  } catch {
    demo = true;
    return demoResponse(method, path, body);
  }
  // Static hosting / dead proxy answer with a non-JSON error page: no API server really answered.
  if (!res.ok && !(res.headers.get('content-type') ?? '').includes('application/json')) {
    demo = true;
    return demoResponse(method, path, body);
  }
  if (!res.ok) {
    if (res.status === 401 && !path.startsWith('/auth/')) window.location.assign('/login');
    const data = await res.json().catch(() => null);
    throw new ApiError(data?.message || `La requête a échoué (${res.status}).`, res.status);
  }
  return res;
}

async function json<T>(method: string, path: string, body?: Body): Promise<T> {
  const text = await (await request(method, path, body)).text();
  return (text ? JSON.parse(text) : null) as T;
}

export function saveFile(url: string, name: string) {
  Object.assign(document.createElement('a'), { href: url, download: name }).click();
}

export const api = {
  get: <T = any>(p: string) => json<T>('GET', p),
  post: <T = any>(p: string, b?: Body) => json<T>('POST', p, b),
  put: <T = any>(p: string, b?: Body) => json<T>('PUT', p, b),
  patch: <T = any>(p: string) => json<T>('PATCH', p),
  del: <T = any>(p: string) => json<T>('DELETE', p),
  /** Fetches a protected file through the session cookie. PDFs open in the viewer, other files are saved. */
  async download(path: string, filename: string) {
    const blob = await (await request('GET', path)).blob();
    if (blob.type === 'application/pdf') {
      // A tiny file without any page content would only show a white sheet.
      const empty = blob.size < 1500 && !(await blob.text()).includes('/Contents');
      window.dispatchEvent(new CustomEvent('stage:pdf', { detail: { blob, name: filename, empty } }));
      return;
    }
    const url = URL.createObjectURL(blob);
    saveFile(url, filename);
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  },
};
