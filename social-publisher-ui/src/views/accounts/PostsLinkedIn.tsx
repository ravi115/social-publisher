import { useState, type FormEvent } from 'react'
import { FiEdit2, FiExternalLink, FiTrash2 } from 'react-icons/fi'
import { api, ApiError, type Account } from '../../api'
import { Confirm, Dialog } from '../../components/Dialog'
import { ErrorText } from '../../components/Feedback'
import { postUrl } from '../../lib/platforms'

/** LinkedIn has no list for us: paste the post's URN to edit its text or delete it. */
export function LinkedInPosts({ account, onUnauthorized }: { account: Account; onUnauthorized: () => void }) {
  const [urn, setUrn] = useState('')
  const [active, setActive] = useState('')
  const [mode, setMode] = useState<'edit' | 'delete'>()
  const [notice, setNotice] = useState('')
  const [error, setError] = useState('')

  const valid = urn.trim().startsWith('urn:li:')
  const open = (next: 'edit' | 'delete') => {
    setNotice('')
    setError('')
    setActive(urn.trim())
    setMode(next)
  }
  const failed = (e: unknown) => (e instanceof ApiError && e.status === 401 ? onUnauthorized() : setError((e as Error).message))

  return (
    <div>
      <p className="muted">
        LinkedIn does not let us list your posts. Paste a post's URN (for example <code>urn:li:share:123</code>; it is the <code>post_id</code> of an upload) to change or remove it.
      </p>
      <div className="field">
        <label htmlFor={`urn-${account.id}`}>Post URN</label>
        <input id={`urn-${account.id}`} value={urn} onChange={(e) => setUrn(e.target.value)} placeholder="urn:li:share:…" autoComplete="off" spellCheck={false} />
        {urn && !valid && <p className="error" role="alert">A URN starts with urn:li:</p>}
      </div>
      <div className="actions">
        <button type="button" disabled={!valid} onClick={() => open('edit')}>
          <FiEdit2 aria-hidden="true" /> Edit text
        </button>
        <button type="button" className="danger" disabled={!valid} onClick={() => open('delete')}>
          <FiTrash2 aria-hidden="true" /> Delete
        </button>
        {valid && postUrl('LINKEDIN', urn.trim()) && (
          <a className="link-btn" href={postUrl('LINKEDIN', urn.trim())} target="_blank" rel="noreferrer">
            Open <FiExternalLink aria-hidden="true" />
          </a>
        )}
      </div>
      {notice && <div className="banner ok" role="status"><span>{notice}</span></div>}
      <ErrorText>{error}</ErrorText>

      {mode === 'edit' && (
        <EditText
          account={account}
          urn={active}
          onClose={() => setMode(undefined)}
          onDone={() => setNotice('The text was changed.')}
          onUnauthorized={onUnauthorized}
        />
      )}
      {mode === 'delete' && (
        <Confirm
          title="Delete this post?"
          text={`${active} is removed from LinkedIn.`}
          action="Delete post"
          onClose={() => setMode(undefined)}
          onConfirm={async () => {
            try {
              await api.deleteLinkedInPost(account.id, active)
              setNotice('The post was deleted.')
              setUrn('')
            } catch (e) {
              failed(e)
            }
          }}
        />
      )}
    </div>
  )
}

function EditText({
  account,
  urn,
  onClose,
  onDone,
  onUnauthorized,
}: {
  account: Account
  urn: string
  onClose: () => void
  onDone: () => void
  onUnauthorized: () => void
}) {
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const save = async (event: FormEvent) => {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api.changeLinkedInPost(account.id, urn, text)
      onDone()
      onClose()
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) onUnauthorized()
      else setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog
      title="Edit the text"
      onClose={onClose}
      footer={
        <>
          <button type="button" onClick={onClose}>Cancel</button>
          <button type="submit" form="edit-text" className="primary" disabled={busy || !text.trim()}>
            {busy ? 'Saving…' : 'Save'}
          </button>
        </>
      }
    >
      <form id="edit-text" onSubmit={save}>
        <p className="muted small"><code>{urn}</code></p>
        <div className="field">
          <label htmlFor="li-text">New text</label>
          <textarea id="li-text" rows={6} maxLength={3000} value={text} onChange={(e) => setText(e.target.value)} />
          <p className="hint">Replaces the post's text. Only the text can be changed.</p>
        </div>
        <ErrorText>{error}</ErrorText>
      </form>
    </Dialog>
  )
}
