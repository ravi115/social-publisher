import { api, type Account, type PlatformObject } from '../api'

const TTL_MS = 5 * 60 * 1000

interface Entry {
  at: number
  map: Map<string, string>
}

const cache = new Map<string, Entry>()
const pending = new Map<string, Promise<Map<string, string>>>()

function instagram(body: PlatformObject): Map<string, string> {
  const map = new Map<string, string>()
  for (const post of (body.data ?? []) as PlatformObject[]) {
    const url = post.thumbnail_url ?? post.media_url
    if (post.id && url) map.set(String(post.id), String(url))
  }
  return map
}

function youtube(body: PlatformObject): Map<string, string> {
  const map = new Map<string, string>()
  for (const item of (body.items ?? []) as PlatformObject[]) {
    const id = item.snippet?.resourceId?.videoId ?? (typeof item.id === 'string' ? item.id : item.id?.videoId)
    const thumbs = item.snippet?.thumbnails
    const url = thumbs?.medium?.url ?? thumbs?.default?.url ?? thumbs?.high?.url
    if (id && url) map.set(String(id), String(url))
  }
  return map
}

/**
 * Thumbnails by post_id, read from the platform's own list and kept in the browser for 5 minutes,
 * so a refresh of the page does not spend the platform's limits. LinkedIn has no list: it returns nothing.
 */
export function thumbnails(account: Account): Promise<Map<string, string>> {
  if (account.platform === 'LINKEDIN') return Promise.resolve(new Map())
  const hit = cache.get(account.id)
  if (hit && Date.now() - hit.at < TTL_MS) return Promise.resolve(hit.map)
  const running = pending.get(account.id)
  if (running) return running

  const read = account.platform === 'INSTAGRAM' ? api.instagramPosts(account.id, 50).then(instagram) : api.youtubeVideos(account.id, 50).then(youtube)
  const promise = read
    .then((map) => {
      cache.set(account.id, { at: Date.now(), map })
      return map
    })
    .catch(() => new Map<string, string>()) // a thumbnail is a nicety: the card works without it
    .finally(() => pending.delete(account.id))
  pending.set(account.id, promise)
  return promise
}
