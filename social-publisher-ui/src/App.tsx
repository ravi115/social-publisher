import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { FiBookOpen, FiGrid, FiLogOut, FiMenu, FiMonitor, FiMoon, FiSearch, FiSun, FiSettings, FiUploadCloud, FiUsers, FiList, FiX } from 'react-icons/fi'
import { forgetKey, storedKey, API_ROOT, type Platform } from './api'
import { PLATFORMS } from './lib/platforms'
import { chooseTheme, storedTheme, type Theme } from './theme/theme'
import { Accounts } from './views/accounts/Accounts'
import { Admin } from './views/admin/Admin'
import { Developers } from './views/Developers'
import { Home } from './views/home/Home'
import { KeyGate } from './views/KeyGate'
import { Upload } from './views/upload/Upload'
import { Uploads } from './views/Uploads'

export type ViewId = 'home' | 'upload' | 'uploads' | 'accounts' | 'admin' | 'developers'
/** Where a link into a view wants it to start (for example the account to upload to). */
export interface Go {
  (view: ViewId, accountId?: string): void
}

const VIEWS: { id: ViewId; label: string; icon: ReactNode }[] = [
  { id: 'home', label: 'Home', icon: <FiGrid /> },
  { id: 'upload', label: 'Upload', icon: <FiUploadCloud /> },
  { id: 'uploads', label: 'Uploads', icon: <FiList /> },
  { id: 'accounts', label: 'Accounts', icon: <FiUsers /> },
  { id: 'admin', label: 'Admin', icon: <FiSettings /> },
  { id: 'developers', label: 'Developers', icon: <FiBookOpen /> },
]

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

function viewFromHash(): ViewId {
  const id = window.location.hash.replace('#', '') as ViewId
  return VIEWS.some((v) => v.id === id) ? id : RESULT ? 'accounts' : 'home'
}

export function App() {
  const [signedIn, setSignedIn] = useState(() => storedKey() !== null)
  const [view, setView] = useState<ViewId>(viewFromHash)
  const [accountId, setAccountId] = useState<string>()
  const [result, setResult] = useState(RESULT)
  const [navOpen, setNavOpen] = useState(false)

  useEffect(() => {
    if (RESULT) window.history.replaceState(null, '', `${window.location.pathname}#accounts`)
    const onHash = () => setView(viewFromHash())
    window.addEventListener('hashchange', onHash)
    return () => window.removeEventListener('hashchange', onHash)
  }, [])

  const signOut = useCallback(() => {
    forgetKey()
    setSignedIn(false)
  }, [])

  const go = useCallback<Go>((next, account) => {
    setAccountId(account)
    setView(next)
    setNavOpen(false)
    window.history.pushState(null, '', `#${next}`)
    window.scrollTo({ top: 0 })
  }, [])

  const current = VIEWS.find((v) => v.id === view)!

  if (!signedIn) {
    return (
      <div className="gate-page">
        <div className="gate-top">
          <ThemeSetting />
        </div>
        <KeyGate onDone={() => setSignedIn(true)} />
      </div>
    )
  }

  return (
    <div className={`shell ${navOpen ? 'nav-open' : ''}`}>
      <a className="skip" href="#content">
        Skip to content
      </a>
      <aside className="sidebar" aria-label="Main">
        <div className="brand">
          <img src="/icon.svg" alt="" width="34" height="34" />
          <span>social-publisher</span>
          <button type="button" className="icon-btn only-narrow" onClick={() => setNavOpen(false)} aria-label="Close menu">
            <FiX aria-hidden="true" />
          </button>
        </div>
        <nav aria-label="Sections">
          <ul>
            {VIEWS.map((v) => (
              <li key={v.id}>
                <a
                  href={`#${v.id}`}
                  aria-current={v.id === view ? 'page' : undefined}
                  onClick={(event) => {
                    event.preventDefault()
                    go(v.id)
                  }}
                >
                  <span className="nav-icon" aria-hidden="true">
                    {v.icon}
                  </span>
                  {v.label}
                </a>
              </li>
            ))}
          </ul>
        </nav>
        <p className="side-foot muted">Key kept in this tab only.</p>
      </aside>
      {navOpen && <div className="scrim" onClick={() => setNavOpen(false)} aria-hidden="true" />}

      <div className="page">
        <header className="topbar">
          <button type="button" className="icon-btn only-narrow" onClick={() => setNavOpen(true)} aria-label="Open menu">
            <FiMenu aria-hidden="true" />
          </button>
          <h1 className="page-title">{current.label}</h1>
          <GoTo go={go} />
          <ThemeSetting />
          <a className="icon-btn" href={`${API_ROOT}/swagger-ui.html`} target="_blank" rel="noreferrer" aria-label="Swagger UI (opens in a new tab)" title="Swagger UI">
            <FiBookOpen aria-hidden="true" />
          </a>
          <button type="button" className="icon-btn" onClick={signOut} aria-label="Forget key" title="Forget key">
            <FiLogOut aria-hidden="true" />
          </button>
        </header>
        <main id="content" tabIndex={-1}>
          {result && (
            <div className={`banner ${result.ok ? 'ok' : 'bad'}`} role="status">
              <span>{result.text}</span>
              <button type="button" className="quiet" onClick={() => setResult(null)}>
                Dismiss
              </button>
            </div>
          )}
          {view === 'home' && <Home onUnauthorized={signOut} go={go} />}
          {view === 'upload' && <Upload onUnauthorized={signOut} go={go} accountId={accountId} />}
          {view === 'uploads' && <Uploads onUnauthorized={signOut} accountId={accountId} go={go} />}
          {view === 'accounts' && <Accounts onUnauthorized={signOut} go={go} accountId={accountId} />}
          {view === 'admin' && <Admin onUnauthorized={signOut} go={go} />}
          {view === 'developers' && <Developers />}
        </main>
      </div>
    </div>
  )
}

/** The header search: jumps to a section. */
function GoTo({ go }: { go: Go }) {
  const [text, setText] = useState('')
  const options = useMemo(() => VIEWS.map((v) => v.label), [])
  return (
    <form
      className="goto"
      role="search"
      onSubmit={(event) => {
        event.preventDefault()
        const q = text.trim().toLowerCase()
        const hit = VIEWS.find((v) => v.label.toLowerCase() === q) ?? VIEWS.find((v) => v.label.toLowerCase().startsWith(q) && q)
        if (hit) {
          go(hit.id)
          setText('')
        }
      }}
    >
      <label htmlFor="goto" className="sr-only">
        Go to a section
      </label>
      <input id="goto" list="goto-list" placeholder="Go to…" value={text} onChange={(e) => setText(e.target.value)} />
      <datalist id="goto-list">
        {options.map((o) => (
          <option key={o} value={o} />
        ))}
      </datalist>
      <button type="submit" className="icon-btn raised" aria-label="Go">
        <FiSearch aria-hidden="true" />
      </button>
    </form>
  )
}

const NEXT: Record<Theme, Theme> = { system: 'light', light: 'dark', dark: 'system' }
const THEME_NAME: Record<Theme, string> = { system: 'System theme', light: 'Light theme', dark: 'Dark theme' }

/** One icon button: it shows the current choice and, when pressed, moves to the next. */
function ThemeSetting() {
  const [theme, setTheme] = useState(storedTheme)
  const Icon = theme === 'dark' ? FiMoon : theme === 'light' ? FiSun : FiMonitor
  return (
    <button
      type="button"
      className="icon-btn raised"
      title={`${THEME_NAME[theme]}. Press to change.`}
      aria-label={`${THEME_NAME[theme]}. Press to change.`}
      onClick={() => {
        chooseTheme(NEXT[theme])
        setTheme(NEXT[theme])
      }}
    >
      <Icon aria-hidden="true" />
    </button>
  )
}
