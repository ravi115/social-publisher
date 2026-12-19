import { useState, type FormEvent } from 'react'
import { api, type AppConfig, type Registration, type SupportedPlatform } from '../api'
import { Logo, PLATFORMS } from '../platforms'
import { useData } from '../useData'

const load = () => Promise.all([api.supported(), api.registrations()])
type Run = (change: () => Promise<unknown>) => Promise<boolean>

export function Admin({ onUnauthorized }: { onUnauthorized: () => void }) {
  const { data, error, run } = useData(load, onUnauthorized)

  if (!data) return <p className={error ? 'error' : 'muted'}>{error || 'Loading…'}</p>
  const [platforms, registrations] = data

  return (
    <>
      <h1>Platform setup</h1>
      <p className="muted">
        Enter each developer app’s details. Register the callback URL shown here in that platform’s developer portal.
      </p>
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      {platforms.map((p) => (
        <PlatformCard key={p.platform} platform={p} registration={registrations.find((r) => r.platform === p.platform)} run={run} />
      ))}
    </>
  )
}

function PlatformCard({ platform, registration, run }: { platform: SupportedPlatform; registration?: Registration; run: Run }) {
  const { name, defaults } = PLATFORMS[platform.platform]
  const [editing, setEditing] = useState(false)
  const [message, setMessage] = useState('')

  const save = async (config: AppConfig) => {
    const saved = await run(() =>
      registration ? api.update(registration.platform, config) : api.register(platform.platform, config),
    )
    if (saved) setEditing(false)
  }

  return (
    <section className="card platform">
      <div className="head">
        <Logo platform={platform.platform} />
        <div className="who">
          <h2>{name}</h2>
          <span className="muted">{platform.post_types.join(', ').toLowerCase()}</span>
        </div>
        <span className={`badge ${!registration ? '' : registration.enabled ? 'ok' : 'bad'}`}>
          {!registration ? 'Not registered' : registration.enabled ? 'Enabled' : 'Disabled'}
        </span>
      </div>

      <p className="callback">
        <span className="muted">Callback URL</span>
        {registration ? <code>{registration.callback_url}</code> : <span>Shown after you register.</span>}
      </p>
      {registration?.message && <p className="warn">{registration.message}</p>}

      {!editing ? (
        <div className="actions">
          <button className="primary" onClick={() => setEditing(true)}>
            {registration ? 'Change credentials' : 'Register'}
          </button>
          {registration &&
            (registration.enabled ? (
              <>
                <input
                  aria-label={`Message shown while ${name} is disabled`}
                  placeholder="Message while disabled (optional)"
                  maxLength={255}
                  value={message}
                  onChange={(e) => setMessage(e.target.value)}
                />
                <button onClick={() => run(() => api.setStatus(registration.platform, false, message || undefined))}>Disable</button>
              </>
            ) : (
              <button onClick={() => run(() => api.setStatus(registration.platform, true))}>Enable</button>
            ))}
          {registration && (
            <button
              className="danger"
              onClick={() => window.confirm(`Delete the ${name} registration?`) && run(() => api.remove(registration.platform))}
            >
              Delete
            </button>
          )}
        </div>
      ) : (
        <ConfigForm
          id={platform.platform}
          keys={Object.keys(platform.app_config)}
          initial={{ ...defaults, ...registration?.app_config }}
          onSave={save}
          onCancel={() => setEditing(false)}
        />
      )}
    </section>
  )
}

function ConfigForm(props: {
  id: string
  keys: string[]
  initial: AppConfig
  onSave: (config: AppConfig) => Promise<void>
  onCancel: () => void
}) {
  const [values, setValues] = useState<AppConfig>(() => Object.fromEntries(props.keys.map((k) => [k, props.initial[k] ?? ''])))
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setBusy(true)
    await props.onSave(values)
    setBusy(false)
  }

  return (
    <form onSubmit={submit}>
      {props.keys.map((key) => (
        <div key={key}>
          <label htmlFor={`${props.id}-${key}`}>{key}</label>
          <input
            id={`${props.id}-${key}`}
            type={key === 'client_secret' ? 'password' : 'text'}
            autoComplete="off"
            spellCheck={false}
            required
            value={values[key]}
            onChange={(e) => setValues({ ...values, [key]: e.target.value })}
          />
        </div>
      ))}
      <div className="actions">
        <button className="primary" disabled={busy}>
          {busy ? 'Saving…' : 'Save'}
        </button>
        <button type="button" onClick={props.onCancel}>
          Cancel
        </button>
      </div>
    </form>
  )
}
