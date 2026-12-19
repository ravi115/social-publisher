import { useState, type FormEvent } from 'react'
import { api, ApiError, forgetKey, storeKey } from '../api'
import { ErrorText } from '../components/Feedback'

export function KeyGate({ onDone }: { onDone: () => void }) {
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
      <img src="/icon.svg" alt="" width="64" height="64" />
      <h1>Enter your API key</h1>
      <p className="muted">It is the APP_API_KEY of this installation and stays in this browser tab only.</p>
      <label htmlFor="api-key">API key</label>
      <input id="api-key" type="password" autoComplete="off" required value={key} onChange={(e) => setKey(e.target.value)} />
      <ErrorText>{error}</ErrorText>
      <button className="primary" disabled={busy}>
        {busy ? 'Checking…' : 'Continue'}
      </button>
    </form>
  )
}
