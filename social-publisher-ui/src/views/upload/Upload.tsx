import { useEffect, useState } from 'react'
import { FiCheckCircle } from 'react-icons/fi'
import { api, type Account } from '../../api'
import { Empty, Loading } from '../../components/Feedback'
import { PlatformLogo } from '../../components/PlatformLogo'
import { useData } from '../../hooks/useData'
import { PLATFORMS } from '../../lib/platforms'
import type { Go } from '../../App'
import { FORMS } from './forms'
import { PostForm } from './PostForm'

const load = () => api.accounts()

export function Upload({ onUnauthorized, go, accountId }: { onUnauthorized: () => void; go: Go; accountId?: string }) {
  const { data: accounts, error } = useData(load, onUnauthorized)
  const [chosen, setChosen] = useState<string | undefined>(accountId)
  const [type, setType] = useState<string>()
  const [accepted, setAccepted] = useState<string>()

  const connected = accounts?.filter((a) => a.status === 'CONNECTED') ?? []
  const account: Account | undefined = accounts?.find((a) => a.id === chosen && a.status === 'CONNECTED') ?? connected[0]

  const forms = account ? FORMS[account.platform] : []
  const form = forms.find((f) => f.type === type) ?? forms[0]

  useEffect(() => setAccepted(undefined), [account?.id, form?.type])

  if (!accounts) return <Loading error={error} />
  if (!account || !form) {
    return (
      <div className="card pad">
        <Empty title="No connected account">Connect an account first, then come back to upload.</Empty>
        <button type="button" className="primary" onClick={() => go('accounts')}>
          Go to Accounts
        </button>
      </div>
    )
  }

  return (
    <div className="upload-layout">
      <section className="card pad" aria-labelledby="acc-title">
        <h2 id="acc-title">1. Account</h2>
        <div className="choice-list" role="radiogroup" aria-labelledby="acc-title">
          {accounts.map((a) => (
            <label key={a.id} className={`choice ${a.id === account.id ? 'on' : ''} ${a.status !== 'CONNECTED' ? 'off' : ''}`}>
              <input
                type="radio"
                name="account"
                checked={a.id === account.id}
                disabled={a.status !== 'CONNECTED'}
                onChange={() => {
                  setChosen(a.id)
                  setType(undefined)
                }}
              />
              <PlatformLogo platform={a.platform} size={28} />
              <span className="who">
                <strong>{a.display_name}</strong>
                <span className="muted small">{a.status === 'CONNECTED' ? (a.username ?? PLATFORMS[a.platform].name) : 'Expired: connect again in Accounts'}</span>
              </span>
            </label>
          ))}
        </div>
      </section>

      <section className="card color-card">
        <div className="card-head purple">
          <div>
            <h2>2. Post type</h2>
            <p>{PLATFORMS[account.platform].name} · {account.display_name}</p>
          </div>
          <div className="tabs" role="tablist" aria-label="Post type">
            {forms.map((f) => (
              <button
                key={f.type}
                role="tab"
                type="button"
                id={`tab-${f.type}`}
                aria-selected={f.type === form.type}
                aria-controls="post-panel"
                tabIndex={f.type === form.type ? 0 : -1}
                onClick={() => setType(f.type)}
                onKeyDown={(event) => {
                  const index = forms.indexOf(form)
                  const next = event.key === 'ArrowRight' ? index + 1 : event.key === 'ArrowLeft' ? index - 1 : null
                  if (next === null) return
                  const target = forms[(next + forms.length) % forms.length]
                  setType(target.type)
                  document.getElementById(`tab-${target.type}`)?.focus()
                }}
              >
                {f.label}
              </button>
            ))}
          </div>
        </div>
        <div className="card-body" id="post-panel" role="tabpanel" aria-labelledby={`tab-${form.type}`}>
          {accepted && (
            <div className="banner ok" role="status">
              <FiCheckCircle aria-hidden="true" />
              <span>
                Accepted. The upload runs in the background (id <code>{accepted}</code>).
              </span>
              <button type="button" className="quiet" onClick={() => go('uploads', account.id)}>
                Track it
              </button>
            </div>
          )}
          <h3 className="form-title">3. Details</h3>
          <PostForm key={`${account.id}:${form.type}`} account={account} form={form} onUnauthorized={onUnauthorized} onAccepted={setAccepted} />
        </div>
      </section>
    </div>
  )
}
