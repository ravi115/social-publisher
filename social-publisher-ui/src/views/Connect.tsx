import { useState } from 'react'
import { api, type Platform } from '../api'
import { Logo, PLATFORMS } from '../platforms'
import { useData } from '../useData'

const load = () => Promise.all([api.supported(), api.accounts()])

export function Connect({ onUnauthorized, goToAdmin }: { onUnauthorized: () => void; goToAdmin: () => void }) {
  const { data, error, run } = useData(load, onUnauthorized)
  const [connecting, setConnecting] = useState<Platform>()

  if (!data) return <p className={error ? 'error' : 'muted'}>{error || 'Loading…'}</p>
  const [platforms, accounts] = data

  const connect = async (platform: Platform) => {
    setConnecting(platform)
    const started = await run(async () => {
      const { authorization_url } = await api.connect(platform)
      window.location.assign(authorization_url)
    })
    if (!started) setConnecting(undefined)
  }

  return (
    <>
      <h1>Connect your apps</h1>
      <p className="muted">Sign in once per account. Only permission to publish is asked for.</p>
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      <div className="grid">
        {platforms.map((p) => {
          const { name } = PLATFORMS[p.platform]
          const down = p.registered && p.enabled === false
          return (
            <section className="card tile" key={p.platform}>
              <Logo platform={p.platform} />
              <h2>{name}</h2>
              {down && <p className="warn">{p.message}</p>}
              {!p.registered && <p className="muted">Not set up yet.</p>}
              {p.registered ? (
                <button className="primary" disabled={down || connecting !== undefined} onClick={() => connect(p.platform)}>
                  {connecting === p.platform ? 'Opening…' : `Connect ${name}`}
                </button>
              ) : (
                <button onClick={goToAdmin}>Set up in Admin</button>
              )}
            </section>
          )
        })}
      </div>

      <h2 className="section">Connected accounts</h2>
      {accounts.length === 0 && <p className="muted">No accounts connected yet.</p>}
      <ul className="accounts">
        {accounts.map((a) => (
          <li className="card" key={a.id}>
            <Logo platform={a.platform} />
            {a.picture_url && <img className="avatar" src={a.picture_url} alt="" referrerPolicy="no-referrer" />}
            <div className="who">
              <strong>{a.display_name}</strong>
              <span className="muted">
                {a.username ?? PLATFORMS[a.platform].name}
                {a.expires_at ? ` · access until ${new Date(a.expires_at).toLocaleDateString()}` : ''}
              </span>
            </div>
            <span className={`badge ${a.status === 'CONNECTED' ? 'ok' : 'bad'}`}>
              {a.status === 'CONNECTED' ? 'Connected' : 'Expired'}
            </span>
            <button
              className="danger"
              onClick={() => window.confirm(`Disconnect ${a.display_name}?`) && run(() => api.disconnect(a.id))}
            >
              Disconnect
            </button>
          </li>
        ))}
      </ul>
    </>
  )
}
