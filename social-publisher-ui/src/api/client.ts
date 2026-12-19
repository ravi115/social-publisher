// The key lives in this tab only (session storage) and is never put in a URL.
const KEY = 'social-publisher-api-key'
export const storedKey = () => sessionStorage.getItem(KEY)
export const storeKey = (key: string) => sessionStorage.setItem(KEY, key)
export const forgetKey = () => sessionStorage.removeItem(KEY)

/** Caddy (and the Vite proxy in development) pass /social-publisher/* to the API. */
export const API_ROOT = '/social-publisher'

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message)
  }
}

export type Query = Record<string, string | number | boolean | undefined>

function withQuery(path: string, query?: Query) {
  if (!query) return path
  const params = new URLSearchParams()
  for (const [name, value] of Object.entries(query)) if (value !== undefined && value !== '') params.set(name, String(value))
  const text = params.toString()
  return text ? `${path}?${text}` : path
}

export async function call<T>(path: string, method = 'GET', body?: unknown, query?: Query): Promise<T> {
  const response = await fetch(`${API_ROOT}/api${withQuery(path, query)}`, {
    method,
    headers: {
      'X-API-Key': storedKey() ?? '',
      Accept: 'application/json',
      ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
    },
    body: body !== undefined ? JSON.stringify(body) : undefined,
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => null)
    throw new ApiError(response.status, problem?.detail ?? problem?.title ?? `Request failed (${response.status})`)
  }
  if (response.status === 204) return undefined as T
  return (await response.json().catch(() => undefined)) as T
}
