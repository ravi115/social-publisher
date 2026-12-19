import { useState, type FormEvent } from 'react'
import { api, type Account, type AppConfig, type Registration, type SupportedPlatform } from '../../api'
import { Confirm } from '../../components/Dialog'
import { ErrorText, Loading } from '../../components/Feedback'
import { SignInNote, signInState } from '../../components/SignInNote'
import { PlatformLogo } from '../../components/PlatformLogo'
import { useData } from '../../hooks/useData'
import { PLATFORMS } from '../../lib/platforms'
import type { Go } from '../../App'
import { Checklist } from './Checklist'

const load = () => Promise.all([api.supported(), api.registrations(), api.accounts()])
type Run = (change: () => Promise<unknown>) => Promise<boolean>

export function Admin({ onUnauthorized, go }: { onUnauthorized: () => void; go: Go }) {
  const { data, error, run } = useData(load, onUnauthorized)

  if (!data) return <Loading error={error} />
  const [platforms, registrations, accounts] = data

  return (
    <>
      <p className="muted lead">
        Set up each platform once: follow its checklist, enter the developer app's details, and register the callback URL in that platform's developer portal.
      </p>
      <ErrorText>{error}</ErrorText>
      <div className="admin-grid">
        {platforms.map((p) => (
          <PlatformCard
            key={p.platform}
            platform={p}
            registration={registrations.find((r) => r.platform === p.platform)}
            accounts={accounts}
            run={run}
            go={go}
          />
        ))}
      </div>
    </>
  )
}

function PlatformCard({
  platform,
  registration,
  accounts,
  run,
  go,
}: {
  platform: SupportedPlatform
  registration?: Registration
  accounts: Account[]
  run: Run
  go: Go
}) {
  const { name, defaults } = PLATFORMS[platform.platform]
  const [editing, setEditing] = useState(false)
  const [message, setMessage] = useState('')
  const [deleting, setDeleting] = useState(false)

  const save = async (config: AppConfig) => {
    const saved = await run(() => (registration ? api.update(registration.platform, config) : api.register(platform.platform, config)))
    if (saved) setEditing(false)
  }

  return (
    <section className="card platform" aria-label={name}>
      <div className="head">
        <PlatformLogo platform={platform.platform} size={40} />
        <div className="who">
          <h2>{name}</h2>
          <span className="muted">{platform.post_types.join(', ').toLowerCase()}</span>
        </div>
        <span className={`badge ${!registration ? '' : registration.enabled ? 'ok' : 'bad'}`}>
          {!registration ? 'Not registered' : registration.enabled ? 'Enabled' : 'Disabled'}
        </span>
      </div>

      <Checklist platform={platform.platform} registration={registration} accounts={accounts} go={go} onRegister={() => setEditing(true)} />

      {accounts
        .filter((a) => a.platform === platform.platform && signInState(a))
        .map((a) => (
          <p className="small" key={a.id}>
            <strong>{a.display_name}</strong>: <SignInNote account={a} />
          </p>
        ))}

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
            <button className="danger" onClick={() => setDeleting(true)}>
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
      {deleting && registration && (
        <Confirm
          title={`Delete the ${name} registration?`}
          text="The saved developer-app details are removed. This is refused while accounts are still connected: disconnect them first."
          action="Delete"
          onClose={() => setDeleting(false)}
          onConfirm={async () => {
            await run(() => api.remove(registration.platform))
          }}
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
        <div className="field" key={key}>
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
