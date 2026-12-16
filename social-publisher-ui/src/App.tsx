import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, ApiError, forgetKey, storedKey, storeKey, type Platform } from './api'
import { PLATFORMS } from './platforms'
import { chooseTheme, storedTheme, type Theme } from './theme'
import { Admin } from './views/Admin'
import { Connect } from './views/Connect'

type View = 'connect' | 'admin'

const RESULTS: Record<string, string> = {
  cancelled: 'Sign-in was cancelled.',
  expired: 'The sign-in expired or was already used. Please try again.',
  permissions: 'A required permission was not granted. Please connect again and allow all of them.',
  platform: 'The platform rejected the sign-in. Please try again.',
  unavailable: 'This platform is currently down. We are working on it.',
  server: 'Something went wrong. Please contact social publisher at social-publisher@gmail.com',
}

/** The result of a sign-in, which the API returns in the query string. */
function signInResult() {
  const query = new URLSearchParams(window.location.search)
  const platform = query.get('platform') as Platform | null
  const name = platform && PLATFORMS[platform] ? PLATFORMS[platform].name : 'Account'
  if (query.get('connected')) return { ok: true, text: `${name} connected.` }
  const error = query.get('error')
  return error ? { ok: false, text: RESULTS[error] ?? RESULTS.server } : null
}

const RESULT = signInResult()

export function App() {
  const [signedIn, setSignedIn] = useState(() => storedKey() !== null)
  const [view, setView] = useState<View>(() => (window.location.hash === '#admin' ? 'admin' : 'connect'))
  const [result, setResult] = useState(RESULT)

  useEffect(() => {
    if (RESULT) window.history.replaceState(null, '', window.location.pathname)
  }, [])

  const signOut = useCallback(() => {
    forgetKey()
    setSignedIn(false)
  }, [])

  const show = (next: View) => {
    setView(next)
    window.history.replaceState(null, '', `#${next}`)
  }

  return (
    <div className="shell">
      <header>
        <div className="brand">
          <img src="/icon.svg" alt="" width="36" height="36" />
          <span>social-publisher</span>
        </div>
        <div className="tools">
          {signedIn && (
            <nav aria-label="Sections">
              <button aria-current={view === 'connect' ? 'page' : undefined} onClick={() => show('connect')}>
                Connect apps
              </button>
              <button aria-current={view === 'admin' ? 'page' : undefined} onClick={() => show('admin')}>
                Admin
              </button>
              <button className="quiet" onClick={signOut}>
                Forget key
              </button>
            </nav>
          )}
          <ThemeSetting />
        </div>
      </header>
      <main>
        {result && (
          <div className={`banner ${result.ok ? 'ok' : 'bad'}`} role="status">
            <span>{result.text}</span>
            <button className="quiet" onClick={() => setResult(null)}>
              Dismiss
            </button>
          </div>
        )}
        {!signedIn ? (
          <KeyGate onDone={() => setSignedIn(true)} />
        ) : view === 'admin' ? (
          <Admin onUnauthorized={signOut} />
        ) : (
          <Connect onUnauthorized={signOut} goToAdmin={() => show('admin')} />
        )}
      </main>
    </div>
  )
}

function ThemeSetting() {
  const [theme, setTheme] = useState(storedTheme)

  return (
    <select
      aria-label="Theme"
      value={theme}
      onChange={(event) => {
        const next = event.target.value as Theme
        chooseTheme(next)
        setTheme(next)
      }}
    >
      <option value="system">System theme</option>
      <option value="light">Light theme</option>
      <option value="dark">Dark theme</option>
    </select>
  )
}

function KeyGate({ onDone }: { onDone: () => void }) {
  const [key, setKey] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setBusy(true)
    setError('')
    storeKey(key.trim())
    try {
      await api.supported()
      onDone()
    } catch (e) {
      forgetKey()
      setError(e instanceof ApiError && e.status === 401 ? 'That key is not correct.' : (e as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="card gate" onSubmit={submit}>
      <h1>Enter your API key</h1>
      <p className="muted">It is the APP_API_KEY of this installation and stays in this browser tab only.</p>
      <label htmlFor="api-key">API key</label>
      <input id="api-key" type="password" autoComplete="off" required value={key} onChange={(e) => setKey(e.target.value)} />
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      <button className="primary" disabled={busy}>
        {busy ? 'Checking…' : 'Continue'}
      </button>
    </form>
  )
}
