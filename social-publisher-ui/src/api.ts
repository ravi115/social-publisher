export type Platform = 'YOUTUBE' | 'LINKEDIN' | 'INSTAGRAM'
export type AppConfig = Record<string, string>

export interface SupportedPlatform {
  platform: Platform
  registered: boolean
  enabled?: boolean
  message?: string
  app_config: AppConfig
  post_types: string[]
  operations: string[]
}

export interface Registration {
  id: string
  platform: Platform
  callback_url: string
  enabled: boolean
  message?: string
  app_config: AppConfig
}

export interface Account {
  id: string
  platform: Platform
  username: string | null
  display_name: string
  picture_url: string | null
  expires_at: string | null
  status: 'CONNECTED' | 'EXPIRED'
}

// The key lives in this tab only and is never put in a URL.
const KEY = 'social-publisher-api-key'
export const storedKey = () => sessionStorage.getItem(KEY)
export const storeKey = (key: string) => sessionStorage.setItem(KEY, key)
export const forgetKey = () => sessionStorage.removeItem(KEY)

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message)
  }
}

async function call<T>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const response = await fetch(`/social-publisher/api${path}`, {
    method,
    headers: {
      'X-API-Key': storedKey() ?? '',
      ...(body ? { 'Content-Type': 'application/json' } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => null)
    throw new ApiError(response.status, problem?.detail ?? `Request failed (${response.status})`)
  }
  return (response.status === 204 ? undefined : await response.json()) as T
}

export const api = {
  supported: () => call<SupportedPlatform[]>('/platforms/supported'),
  registrations: () => call<Registration[]>('/platforms'),
  register: (platform: Platform, app_config: AppConfig) =>
    call<Registration>('/platforms', 'POST', { platform, app_config }),
  update: (platform: Platform, app_config: AppConfig) => call<Registration>(`/platforms/${platform}`, 'PUT', { app_config }),
  setStatus: (platform: Platform, enabled: boolean, message?: string) =>
    call<Registration>(`/platforms/${platform}/status`, 'PUT', { enabled, message }),
  remove: (platform: Platform) => call<void>(`/platforms/${platform}`, 'DELETE'),
  connect: (platform: Platform) =>
    call<{ authorization_url: string }>(`/platforms/${platform}/connect`, 'POST'),
  accounts: () => call<Account[]>('/accounts'),
  disconnect: (id: string) => call<void>(`/accounts/${id}`, 'DELETE'),
}
