export class ApiError extends Error {
  constructor(message: string, public status: number) { super(message); }
}

type Body = Record<string, unknown> | FormData;

async function request(method: string, path: string, body?: Body): Promise<Response> {
  const isForm = body instanceof FormData;
  const res = await fetch('/api' + path, {
    method,
    credentials: 'include',
    headers: body && !isForm ? { 'Content-Type': 'application/json' } : undefined,
    body: body ? (isForm ? body : JSON.stringify(body)) : undefined,
  });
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

export const api = {
  get: <T = any>(p: string) => json<T>('GET', p),
  post: <T = any>(p: string, b?: Body) => json<T>('POST', p, b),
  put: <T = any>(p: string, b?: Body) => json<T>('PUT', p, b),
  patch: <T = any>(p: string) => json<T>('PATCH', p),
  del: <T = any>(p: string) => json<T>('DELETE', p),
  /** Downloads a protected file through the session cookie. */
  async download(path: string, filename: string) {
    const blob = await (await request('GET', path)).blob();
    const url = URL.createObjectURL(blob);
    const a = Object.assign(document.createElement('a'), { href: url, download: filename });
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  },
};
