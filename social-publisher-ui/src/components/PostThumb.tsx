import { useState } from 'react'
import type { Platform } from '../api'
import { PlatformLogo } from './PlatformLogo'

/** A post's picture, or the platform's logo on a tile when there is none (or it failed to load). */
export function PostThumb({ platform, src, size = 56 }: { platform: Platform; src?: string; size?: number }) {
  const [broken, setBroken] = useState(false)
  return (
    <span className="thumb" style={{ width: size, height: size }}>
      {src && !broken ? (
        <img src={src} alt="" loading="lazy" referrerPolicy="no-referrer" onError={() => setBroken(true)} />
      ) : (
        <PlatformLogo platform={platform} size={size * 0.5} />
      )}
    </span>
  )
}
