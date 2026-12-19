import { useState } from 'react'
import { api, type Account } from '../api'

const DAY = 86_400_000

/** What the end of the platform sign-in means for this account; null when nothing needs saying. */
export function signInState(account: Account): { tone: 'grey' | 'amber' | 'red'; text: string; reconnect: boolean } | null {
  if (account.platform === 'YOUTUBE' && account.status === 'CONNECTED') return null // renews itself
  if (account.status === 'EXPIRED') return { tone: 'red', text: 'Sign-in expired. Reconnect to publish.', reconnect: true }
  if (!account.expires_at) return null
  const left = new Date(account.expires_at).getTime() - Date.now()
  if (left <= 0) return { tone: 'red', text: 'Sign-in expired. Reconnect to publish.', reconnect: true }
  const date = new Date(account.expires_at).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' })
  return { tone: left > 7 * DAY ? 'grey' : 'amber', text: `Reconnect by ${date} to keep publishing`, reconnect: left <= 7 * DAY }
}

export function SignInNote({ account }: { account: Account }) {
  const state = signInState(account)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  if (!state) return null

  const reconnect = async () => {
    setBusy(true)
    setError('')
    try {
      window.location.assign((await api.connect(account.platform)).authorization_url)
    } catch (e) {
      setError((e as Error).message)
      setBusy(false)
    }
  }

  return (
    <span className={`signin ${state.tone}`}>
      <span>{state.text}</span>
      {state.reconnect && (
        <button type="button" className="small-btn" disabled={busy} onClick={reconnect}>
          {busy ? 'Opening…' : 'Reconnect'}
        </button>
      )}
      {error && <span className="error" role="alert">{error}</span>}
    </span>
  )
}
