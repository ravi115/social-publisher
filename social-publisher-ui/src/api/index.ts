import { call } from './client'
import type {
  Account,
  AppConfig,
  Platform,
  PlatformObject,
  Registration,
  SupportedPlatform,
  Upload,
  UploadAccepted,
  UploadPage,
  UploadQuery,
} from './types'

export * from './client'
export * from './types'

const account = (id: string) => `/accounts/${id}`

export const api = {
  // Platform
  supported: () => call<SupportedPlatform[]>('/platforms/supported'),
  registrations: () => call<Registration[]>('/platforms'),
  register: (platform: Platform, app_config: AppConfig) => call<Registration>('/platforms', 'POST', { platform, app_config }),
  update: (platform: Platform, app_config: AppConfig) => call<Registration>(`/platforms/${platform}`, 'PUT', { app_config }),
  setStatus: (platform: Platform, enabled: boolean, message?: string) =>
    call<Registration>(`/platforms/${platform}/status`, 'PUT', { enabled, message }),
  remove: (platform: Platform) => call<void>(`/platforms/${platform}`, 'DELETE'),

  // Login and accounts
  connect: (platform: Platform) => call<{ authorization_url: string }>(`/platforms/${platform}/connect`, 'POST'),
  accounts: () => call<Account[]>('/accounts'),
  disconnect: (id: string) => call<void>(account(id), 'DELETE'),

  // Upload
  uploads: (id: string, query: UploadQuery = {}) => call<UploadPage>(`${account(id)}/uploads`, 'GET', undefined, { ...query }),
  upload: (id: string, uploadId: string) => call<Upload>(`${account(id)}/uploads/${uploadId}`),
  /** Posts to `/accounts/{id}/<path>` (for example `instagram/reels`); returns 202 with the upload id. */
  publish: (id: string, path: string, body: unknown, query?: Record<string, string | boolean | undefined>) =>
    call<UploadAccepted>(`${account(id)}/${path}`, 'POST', body, query),

  // Instagram
  instagramPosts: (id: string, limit = 25, after?: string) =>
    call<PlatformObject>(`${account(id)}/instagram/posts`, 'GET', undefined, { limit, after }),

  // YouTube
  youtubeVideos: (id: string, maxResults = 25, pageToken?: string) =>
    call<PlatformObject>(`${account(id)}/youtube/videos`, 'GET', undefined, { maxResults, pageToken }),
  youtubeVideo: (id: string, videoId: string) => call<PlatformObject>(`${account(id)}/youtube/videos/${encodeURIComponent(videoId)}`),
  changeYoutubeVideo: (id: string, videoId: string, body: PlatformObject) =>
    call<PlatformObject>(`${account(id)}/youtube/videos/${encodeURIComponent(videoId)}`, 'PUT', body),
  deleteYoutubeVideo: (id: string, videoId: string) =>
    call<void>(`${account(id)}/youtube/videos/${encodeURIComponent(videoId)}`, 'DELETE'),

  // LinkedIn (post_id is the post URN, URL-encoded)
  changeLinkedInPost: (id: string, urn: string, commentary: string) =>
    call<void>(`${account(id)}/linkedin/posts/${encodeURIComponent(urn)}`, 'PUT', { commentary }),
  deleteLinkedInPost: (id: string, urn: string) => call<void>(`${account(id)}/linkedin/posts/${encodeURIComponent(urn)}`, 'DELETE'),
}
