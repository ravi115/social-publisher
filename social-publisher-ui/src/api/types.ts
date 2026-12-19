// Types written by hand from rest-base/src/main/resources/social-publisher.yaml.

export type Platform = 'YOUTUBE' | 'LINKEDIN' | 'INSTAGRAM'
export type AppConfig = Record<string, string>
export type PostType =
  | 'TEXT'
  | 'IMAGE'
  | 'CAROUSEL'
  | 'VIDEO'
  | 'REEL'
  | 'STORY'
  | 'DOCUMENT'
  | 'ARTICLE'
  | 'POLL'
  | 'RESHARE'
export type UploadStatus = 'ACCEPTED' | 'PROCESSING' | 'PUBLISHING' | 'PUBLISHED' | 'FAILED'

export interface SupportedPlatform {
  platform: Platform
  registered: boolean
  enabled?: boolean
  message?: string
  app_config: AppConfig
  post_types: PostType[]
  operations: ('PUBLISH' | 'GET' | 'LIST' | 'CHANGE' | 'DELETE')[]
}

export interface Registration {
  id: string
  platform: Platform
  callback_url: string
  enabled: boolean
  message?: string
  app_config: AppConfig
  created_at: string
  updated_at: string
}

export interface Account {
  id: string
  platform: Platform
  external_id: string
  username: string | null
  display_name: string
  picture_url: string | null
  scopes: string[]
  token_issued_at: string
  expires_at: string | null
  status: 'CONNECTED' | 'EXPIRED'
  created_at: string
  updated_at: string
}

export interface UploadError {
  source: 'PLATFORM' | 'NETWORK' | 'SERVICE'
  status?: number
  detail: string
  platform_error?: Record<string, unknown>
}

export interface Upload {
  upload_id: string
  platform: Platform
  post_type: PostType
  status: UploadStatus
  post_id: string | null
  permalink: string | null
  error: UploadError | null
  created_at: string
  updated_at: string
}

export interface UploadPage {
  items: Upload[]
  page: number
  size: number
  total: number
}

export interface UploadAccepted {
  upload_id: string
  status: UploadStatus
}

export interface UploadQuery {
  status?: UploadStatus
  platform?: Platform
  post_type?: PostType
  page?: number
  size?: number
}

/** What a platform returns as it is. */
export type PlatformObject = Record<string, any> // eslint-disable-line @typescript-eslint/no-explicit-any
