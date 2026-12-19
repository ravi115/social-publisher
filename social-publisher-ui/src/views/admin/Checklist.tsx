import { useState } from 'react'
import { FiCheckCircle, FiCircle, FiExternalLink } from 'react-icons/fi'
import type { Account, Platform, Registration } from '../../api'
import { CopyButton } from '../../components/CopyButton'
import { PLATFORMS } from '../../lib/platforms'
import type { Go } from '../../App'

interface Guide {
  portal: { label: string; url: string }
  create: string
  products: string[]
}

// From knowledgebase/curl/<platform>.md
const GUIDES: Record<Platform, Guide> = {
  YOUTUBE: {
    portal: { label: 'Google Cloud console', url: 'https://console.cloud.google.com/' },
    create: 'Create a project, set up the consent screen (audience External) and add yourself as a test user. Then create an OAuth client of type Web application.',
    products: ['Enable YouTube Data API v3.', 'Allow the scope youtube.force-ssl (upload, change and delete videos).'],
  },
  LINKEDIN: {
    portal: { label: 'LinkedIn developer apps', url: 'https://www.linkedin.com/developers/apps' },
    create: 'Create the app (a LinkedIn Page is needed to own it).',
    products: ['Add the product Sign In with LinkedIn using OpenID Connect.', 'Add the product Share on LinkedIn (gives w_member_social, the permission to post).'],
  },
  INSTAGRAM: {
    portal: { label: 'Meta for Developers', url: 'https://developers.facebook.com/apps/' },
    create: 'Create the app and add the Instagram account owner as a tester until Meta approves the app.',
    products: [
      'Add Facebook Login for Business and make a configuration of type Instagram API (Unified Login).',
      'Give it the permissions instagram_basic and instagram_content_publish, and keep its ID (config_id).',
    ],
  },
}

const storeKey = (platform: Platform) => `setup-${platform}`
const read = (platform: Platform): boolean[] => {
  try {
    const value = JSON.parse(localStorage.getItem(storeKey(platform)) ?? '[]')
    return [Boolean(value[0]), Boolean(value[1]), Boolean(value[2])]
  } catch {
    return [false, false, false]
  }
}

/** Six steps to get a platform working. Steps 4 to 6 tick by themselves; 1 to 3 are ticked by hand (kept in this browser). */
export function Checklist({
  platform,
  registration,
  accounts,
  go,
  onRegister,
}: {
  platform: Platform
  registration?: Registration
  accounts: Account[]
  go: Go
  onRegister: () => void
}) {
  const [manual, setManual] = useState(() => read(platform))
  const guide = GUIDES[platform]
  const { name } = PLATFORMS[platform]
  const tick = (index: number) =>
    setManual((old) => {
      const next = old.map((v, i) => (i === index ? !v : v))
      localStorage.setItem(storeKey(platform), JSON.stringify(next))
      return next
    })

  const auto = [!!registration, !!registration?.enabled, accounts.some((a) => a.platform === platform)]
  const done = [...manual, ...auto]
  const complete = done.every(Boolean)

  const hand = (index: number, label: string) => (
    <label className="check">
      <input type="checkbox" checked={manual[index]} onChange={() => tick(index)} />
      <span className="sr-only">Mark as done: </span>
      {label}
    </label>
  )

  return (
    <details className="checklist" open={!complete}>
      <summary>
        Set up {name}
        <span className={`badge ${complete ? 'ok' : 'info'}`}>{done.filter(Boolean).length} of 6</span>
      </summary>
      <ol>
        <li className={manual[0] ? 'done' : ''}>
          {hand(0, 'Create the developer app')}
          <p className="muted small">
            <a href={guide.portal.url} target="_blank" rel="noreferrer">
              {guide.portal.label} <FiExternalLink aria-hidden="true" />
            </a>
            . {guide.create}
          </p>
        </li>
        <li className={manual[1] ? 'done' : ''}>
          {hand(1, 'Switch on the products and permissions it needs')}
          <ul className="muted small">
            {guide.products.map((p) => (
              <li key={p}>{p}</li>
            ))}
          </ul>
        </li>
        <li className={manual[2] ? 'done' : ''}>
          {hand(2, 'Add our callback URL in the portal')}
          {registration ? (
            <p className="callback-line small">
              <code>{registration.callback_url}</code>
              <CopyButton text={registration.callback_url} label="Copy callback URL" />
            </p>
          ) : (
            <p className="muted small">It is shown here once you register (step 4).</p>
          )}
        </li>
        <li className={auto[0] ? 'done' : ''}>
          <Auto on={auto[0]} label="Paste the credentials here and Register" />
          {!registration && (
            <button type="button" className="primary small-btn" onClick={onRegister}>
              Register {name}
            </button>
          )}
        </li>
        <li className={auto[1] ? 'done' : ''}>
          <Auto on={auto[1]} label="Enable the platform" />
          {registration && !registration.enabled && <p className="muted small">Use Enable on the card below.</p>}
        </li>
        <li className={auto[2] ? 'done' : ''}>
          <Auto on={auto[2]} label="Connect an account to test it" />
          {auto[0] && auto[1] && !auto[2] && (
            <button type="button" className="small-btn" onClick={() => go('accounts')}>
              Go to Accounts
            </button>
          )}
        </li>
      </ol>
    </details>
  )
}

function Auto({ on, label }: { on: boolean; label: string }) {
  return (
    <span className={`auto ${on ? 'on' : ''}`}>
      {on ? <FiCheckCircle aria-hidden="true" /> : <FiCircle aria-hidden="true" />}
      <span className="sr-only">{on ? 'Done: ' : 'Not done: '}</span>
      {label}
    </span>
  )
}
