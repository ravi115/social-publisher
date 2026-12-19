import { useCallback, useEffect, useState } from 'react'
import { FiExternalLink } from 'react-icons/fi'
import { api, ApiError, type Account, type Upload } from '../api'
import { CopyButton } from '../components/CopyButton'
import { Dialog } from '../components/Dialog'
import { ErrorText } from '../components/Feedback'
import { PlatformLogo } from '../components/PlatformLogo'
import { StatusBadge, StepLine } from '../components/StatusBadge'
import { usePolling } from '../hooks/useData'
import { dateTime } from '../lib/format'
import { PLATFORMS, POST_TYPE_NAMES, postUrl } from '../lib/platforms'
import type { Go } from '../App'

/** The side panel of one upload: its steps, the link to the post, and for a failure the reason. */
export function UploadPanel({
  account,
  upload,
  onClose,
  onUnauthorized,
  go,
}: {
  account: Account
  upload: Upload
  onClose: () => void
  onUnauthorized: () => void
  go: Go
}) {
  const [current, setCurrent] = useState(upload)
  const [error, setError] = useState('')

  const refresh = useCallback(async () => {
    try {
      setCurrent(await api.upload(account.id, upload.upload_id))
      setError('')
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) onUnauthorized()
      else setError((e as Error).message)
    }
  }, [account.id, upload.upload_id, onUnauthorized])

  useEffect(() => {
    void refresh()
  }, [refresh])
  const unfinished = current.status !== 'PUBLISHED' && current.status !== 'FAILED'
  usePolling(refresh, unfinished ? 5000 : null)

  const link = current.permalink ?? (current.post_id ? postUrl(current.platform, current.post_id) : undefined)

  return (
    <Dialog title={`${POST_TYPE_NAMES[current.post_type]} upload`} onClose={onClose} side>
      <div className="panel-who">
        <PlatformLogo platform={current.platform} size={28} />
        <div>
          <strong>{account.display_name}</strong>
          <span className="muted small"> · {PLATFORMS[current.platform].name}</span>
        </div>
        <StatusBadge status={current.status} />
      </div>
      <ErrorText>{error}</ErrorText>
      <StepLine status={current.status} />

      <dl className="facts">
        {link && (
          <>
            <dt>Post</dt>
            <dd>
              <a href={link} target="_blank" rel="noreferrer">
                Open the post <FiExternalLink aria-hidden="true" />
              </a>
            </dd>
          </>
        )}
        {current.post_id && (
          <>
            <dt>post_id</dt>
            <dd className="with-copy">
              <code>{current.post_id}</code>
              <CopyButton text={current.post_id} label="Copy post_id" />
            </dd>
          </>
        )}
        <dt>upload_id</dt>
        <dd className="with-copy">
          <code>{current.upload_id}</code>
          <CopyButton text={current.upload_id} label="Copy upload_id" />
        </dd>
        <dt>Created</dt>
        <dd>{dateTime(current.created_at)}</dd>
        <dt>Updated</dt>
        <dd>{dateTime(current.updated_at)}</dd>
      </dl>

      {current.status === 'PUBLISHED' && !current.post_id && (
        <p className="note">
          Published. Find the post in the list.{' '}
          <button type="button" className="link" onClick={() => go('accounts', account.id)}>
            Open the account's posts
          </button>
        </p>
      )}

      {current.status === 'FAILED' && current.error && (
        <section className="failure" aria-label="Error">
          <h3>What went wrong</h3>
          <dl className="facts">
            <dt>Who failed</dt>
            <dd>
              {{ PLATFORM: `${PLATFORMS[current.platform].name} refused it`, NETWORK: 'The platform did not answer', SERVICE: 'Our own service' }[current.error.source]}
            </dd>
            {current.error.status !== undefined && (
              <>
                <dt>Status</dt>
                <dd>{current.error.status}</dd>
              </>
            )}
            <dt>Message</dt>
            <dd>{current.error.detail}</dd>
          </dl>
          {current.error.platform_error && (
            <>
              <h4>The platform's own error</h4>
              <pre tabIndex={0} className="json">
                {JSON.stringify(current.error.platform_error, null, 2)}
              </pre>
            </>
          )}
        </section>
      )}
    </Dialog>
  )
}
