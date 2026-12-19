import { useEffect, useRef, useState } from 'react'
import { api, ApiError, type Account, type Platform } from '../../api'
import { Confirm } from '../../components/Dialog'
import { ColorCard, Empty, ErrorText, Loading } from '../../components/Feedback'
import { SignInNote } from '../../components/SignInNote'
import { PlatformLogo } from '../../components/PlatformLogo'
import { useData } from '../../hooks/useData'
import { PLATFORMS } from '../../lib/platforms'
import type { Go } from '../../App'
import { InstagramPosts } from './PostsInstagram'
import { LinkedInPosts } from './PostsLinkedIn'
import { YouTubePosts } from './PostsYouTube'

const load = () => Promise.all([api.supported(), api.accounts()])

export function Accounts({ onUnauthorized, go, accountId }: { onUnauthorized: () => void; go: Go; accountId?: string }) {
  const { data, error, reload } = useData(load, onUnauthorized)
  const [connecting, setConnecting] = useState<Platform>()
  const [problem, setProblem] = useState('')
  const [leaving, setLeaving] = useState<Account>()
  const [openPosts, setOpenPosts] = useState<string | undefined>(accountId)

  if (!data) return <Loading error={error} />
  const [platforms, accounts] = data

  const connect = async (platform: Platform) => {
    setConnecting(platform)
    setProblem('')
    try {
      const { authorization_url } = await api.connect(platform)
      window.location.assign(authorization_url)
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) onUnauthorized()
      else setProblem((e as Error).message)
      setConnecting(undefined)
    }
  }

  const disconnect = async (account: Account) => {
    setProblem('')
    try {
      await api.disconnect(account.id)
      await reload()
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) onUnauthorized()
      else setProblem(e instanceof ApiError && e.status === 409 ? 'An upload is still running for this account. Try again when it has finished.' : (e as Error).message)
    }
  }

  return (
    <>
      <ColorCard tone="purple" title="Connect an account" subtitle="Sign in once per account. Only permission to publish is asked for.">
        <div className="tiles">
          {platforms.map((p) => {
            const { name } = PLATFORMS[p.platform]
            const down = p.registered && p.enabled === false
            return (
              <div className="tile-card" key={p.platform}>
                <PlatformLogo platform={p.platform} size={40} />
                <h3>{name}</h3>
                {down && <p className="warn">{p.message}</p>}
                {!p.registered && <p className="muted small">Not set up yet.</p>}
                {p.registered ? (
                  <button className="primary" disabled={down || connecting !== undefined} onClick={() => connect(p.platform)}>
                    {connecting === p.platform ? 'Opening…' : `Connect ${name}`}
                  </button>
                ) : (
                  <button onClick={() => go('admin')}>Set up in Admin</button>
                )}
              </div>
            )
          })}
        </div>
        <ErrorText>{problem || error}</ErrorText>
      </ColorCard>

      <h2 className="section">Connected accounts</h2>
      {accounts.length === 0 && (
        <div className="card pad">
          <Empty title="No accounts connected yet" />
        </div>
      )}
      <ul className="accounts">
        {accounts.map((a) => (
          <AccountRow
            key={a.id}
            account={a}
            open={openPosts === a.id}
            focus={accountId === a.id}
            onToggle={() => setOpenPosts(openPosts === a.id ? undefined : a.id)}
            onDisconnect={() => setLeaving(a)}
            go={go}
            onUnauthorized={onUnauthorized}
          />
        ))}
      </ul>
      {leaving && (
        <Confirm
          title={`Disconnect ${leaving.display_name}?`}
          text="The stored sign-in is deleted and the app stops posting for this account. To withdraw access at the platform too, remove the app in the platform's settings."
          action="Disconnect"
          onClose={() => setLeaving(undefined)}
          onConfirm={() => disconnect(leaving)}
        />
      )}
    </>
  )
}

function AccountRow({
  account: a,
  open,
  focus,
  onToggle,
  onDisconnect,
  go,
  onUnauthorized,
}: {
  account: Account
  open: boolean
  focus: boolean
  onToggle: () => void
  onDisconnect: () => void
  go: Go
  onUnauthorized: () => void
}) {
  const ref = useRef<HTMLLIElement>(null)
  useEffect(() => {
    if (focus) ref.current?.scrollIntoView({ block: 'start' })
  }, [focus])
  const panel = `posts-${a.id}`

  return (
    <li className="card account-row" ref={ref}>
      <div className="line">
        <PlatformLogo platform={a.platform} size={32} />
        {a.picture_url && <img className="avatar" src={a.picture_url} alt="" referrerPolicy="no-referrer" />}
        <div className="who">
          <strong>{a.display_name}</strong>
          <span className="muted">
            {a.username ?? PLATFORMS[a.platform].name}
          </span>
          <SignInNote account={a} />
        </div>
        <span className={`badge ${a.status === 'CONNECTED' ? 'ok' : 'bad'}`}>{a.status === 'CONNECTED' ? 'Connected' : 'Expired'}</span>
        <div className="row-actions">
          <button type="button" className="primary" disabled={a.status !== 'CONNECTED'} onClick={() => go('upload', a.id)}>
            Upload
          </button>
          <button type="button" aria-expanded={open} aria-controls={panel} onClick={onToggle}>
            Posts
          </button>
          <button type="button" className="danger" onClick={onDisconnect}>
            Disconnect
          </button>
        </div>
      </div>
      {open && (
        <div id={panel} className="posts-panel">
          {a.status !== 'CONNECTED' ? (
            <p className="muted">The sign-in has expired. Connect {PLATFORMS[a.platform].name} again to see posts.</p>
          ) : a.platform === 'INSTAGRAM' ? (
            <InstagramPosts account={a} onUnauthorized={onUnauthorized} />
          ) : a.platform === 'YOUTUBE' ? (
            <YouTubePosts account={a} onUnauthorized={onUnauthorized} />
          ) : (
            <LinkedInPosts account={a} onUnauthorized={onUnauthorized} />
          )}
        </div>
      )}
    </li>
  )
}
