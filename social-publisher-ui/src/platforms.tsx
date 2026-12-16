import { FaInstagram, FaLinkedinIn, FaYoutube } from 'react-icons/fa6'
import type { Platform } from './api'

export const PLATFORMS: Record<Platform, { name: string; Icon: typeof FaYoutube; defaults: Record<string, string> }> = {
  YOUTUBE: {
    name: 'YouTube',
    Icon: FaYoutube,
    defaults: { scope: 'https://www.googleapis.com/auth/youtube.force-ssl' },
  },
  LINKEDIN: {
    name: 'LinkedIn',
    Icon: FaLinkedinIn,
    defaults: { scope: 'openid profile w_member_social', 'Linkedin-Version': '202611', 'X-Restli-Protocol-Version': '2.0.0' },
  },
  INSTAGRAM: { name: 'Instagram', Icon: FaInstagram, defaults: { api_version: 'v27.0' } },
}

export function Logo({ platform }: { platform: Platform }) {
  const { Icon } = PLATFORMS[platform]
  return (
    <span className={`logo logo-${platform.toLowerCase()}`} aria-hidden="true">
      <Icon />
    </span>
  )
}
