import type { Platform, PostType } from '../api'

export const PLATFORM_LIST: Platform[] = ['YOUTUBE', 'LINKEDIN', 'INSTAGRAM']

export const PLATFORMS: Record<Platform, { name: string; defaults: Record<string, string>; slug: string }> = {
  YOUTUBE: {
    name: 'YouTube',
    slug: 'youtube',
    defaults: { scope: 'https://www.googleapis.com/auth/youtube.force-ssl' },
  },
  LINKEDIN: {
    name: 'LinkedIn',
    slug: 'linkedin',
    defaults: { scope: 'openid profile w_member_social', 'Linkedin-Version': '202611', 'X-Restli-Protocol-Version': '2.0.0' },
  },
  INSTAGRAM: { name: 'Instagram', slug: 'instagram', defaults: { api_version: 'v27.0' } },
}

export const POST_TYPE_NAMES: Record<PostType, string> = {
  TEXT: 'Text',
  IMAGE: 'Image',
  CAROUSEL: 'Carousel',
  VIDEO: 'Video',
  REEL: 'Reel',
  STORY: 'Story',
  DOCUMENT: 'Document',
  ARTICLE: 'Article',
  POLL: 'Poll',
  RESHARE: 'Reshare',
}

/** Where a post lives, for a LinkedIn URN or a YouTube video id; Instagram and others use the permalink. */
export function postUrl(platform: Platform, postId: string): string | undefined {
  if (platform === 'YOUTUBE') return `https://www.youtube.com/watch?v=${encodeURIComponent(postId)}`
  if (platform === 'LINKEDIN' && postId.startsWith('urn:')) return `https://www.linkedin.com/feed/update/${encodeURIComponent(postId)}/`
  return undefined
}
