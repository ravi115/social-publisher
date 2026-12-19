import { useId } from 'react'
import type { Platform } from '../api'
import { PLATFORMS } from '../lib/platforms'

// The platforms' own marks in their official colours, unchanged. Do not recolour or restyle them.

function YouTubeMark() {
  return (
    <svg viewBox="0 0 28 20" focusable="false">
      <path
        fill="#FF0000"
        d="M27.4 3.1A3.5 3.5 0 0 0 24.9.6C22.7 0 14 0 14 0S5.3 0 3.1.6A3.5 3.5 0 0 0 .6 3.1C0 5.3 0 10 0 10s0 4.7.6 6.9a3.5 3.5 0 0 0 2.5 2.5C5.3 20 14 20 14 20s8.7 0 10.9-.6a3.5 3.5 0 0 0 2.5-2.5C28 14.7 28 10 28 10s0-4.7-.6-6.9Z"
      />
      <path fill="#FFFFFF" d="m11.2 14.3 7.2-4.3-7.2-4.3v8.6Z" />
    </svg>
  )
}

function LinkedInMark() {
  return (
    <svg viewBox="0 0 24 24" focusable="false">
      <rect width="24" height="24" rx="2.6" fill="#0A66C2" />
      <path
        fill="#FFFFFF"
        d="M20.447 20.452h-3.554v-5.569c0-1.328-.027-3.037-1.852-3.037-1.853 0-2.136 1.445-2.136 2.939v5.667H9.351V9h3.414v1.561h.046c.477-.9 1.637-1.85 3.37-1.85 3.601 0 4.267 2.37 4.267 5.455v6.286ZM5.337 7.433a2.062 2.062 0 1 1 0-4.125 2.062 2.062 0 0 1 0 4.125Zm1.782 13.019H3.555V9h3.564v11.452Z"
      />
    </svg>
  )
}

function InstagramMark() {
  const id = useId()
  return (
    <svg viewBox="0 0 24 24" focusable="false">
      <defs>
        <radialGradient id={id} cx="0.3" cy="1.07" r="1.2" fx="0.3" fy="1.07">
          <stop offset="0" stopColor="#FEDA75" />
          <stop offset="0.25" stopColor="#FA7E1E" />
          <stop offset="0.5" stopColor="#D62976" />
          <stop offset="0.75" stopColor="#962FBF" />
          <stop offset="1" stopColor="#4F5BD5" />
        </radialGradient>
      </defs>
      <rect width="24" height="24" rx="6.2" fill={`url(#${id})`} />
      <rect x="4.7" y="4.7" width="14.6" height="14.6" rx="4.3" fill="none" stroke="#FFFFFF" strokeWidth="1.7" />
      <circle cx="12" cy="12" r="3.4" fill="none" stroke="#FFFFFF" strokeWidth="1.7" />
      <circle cx="16.5" cy="7.5" r="1" fill="#FFFFFF" />
    </svg>
  )
}

const MARKS: Record<Platform, () => React.JSX.Element> = {
  YOUTUBE: YouTubeMark,
  LINKEDIN: LinkedInMark,
  INSTAGRAM: InstagramMark,
}

/** The platform's real logo. Decorative by default (its name is always next to it); pass `label` to name it. */
export function PlatformLogo({ platform, size = 32, label }: { platform: Platform; size?: number; label?: boolean }) {
  const Mark = MARKS[platform]
  return (
    <span
      className="platform-logo"
      style={{ width: size, height: platform === 'YOUTUBE' ? size * 0.72 : size }}
      {...(label ? { role: 'img', 'aria-label': PLATFORMS[platform].name } : { 'aria-hidden': true })}
    >
      <Mark />
    </span>
  )
}
