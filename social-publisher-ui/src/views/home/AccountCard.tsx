import { useCallback, useEffect, useRef, useState } from 'react'
import { FiAlertTriangle, FiCheckCircle, FiExternalLink, FiLoader } from 'react-icons/fi'
import { api, type Account, type Upload } from '../../api'
import { PlatformLogo } from '../../components/PlatformLogo'
import { PostThumb } from '../../components/PostThumb'
import { SignInNote } from '../../components/SignInNote'
import { StatusBadge, StepLine } from '../../components/StatusBadge'
import { useFailure, usePolling } from '../../hooks/useData'
import { useInView } from '../../hooks/useInView'
import { timeAgo } from '../../lib/format'
import { PLATFORMS, POST_TYPE_NAMES, postUrl } from '../../lib/platforms'
import { thumbnails } from '../../lib/thumbnails'
import type { Go } from '../../App'

export interface Counts {
  ongoing: number
  published: number
  failed: number
}

const ONGOING = ['ACCEPTED', 'PROCESSING', 'PUBLISHING'] as const

/** One card per connection: what is running, what was published and what failed. */
export function AccountCard({
  account,
  go,
  onCounts,
  onUnauthorized,
}: {
  account: Account
  go: Go
  onCounts: (id: string, counts: Counts) => void
  onUnauthorized: () => void
}) {
  const [ongoing, setOngoing] = useState<Upload[]>()
  const [published, setPublished] = useState<Upload[]>([])
  const [failed, setFailed] = useState<Upload[]>([])
  const [totals, setTotals] = useState({ published: 0, failed: 0 })
  const [pictures, setPictures] = useState<Map<string, string>>(new Map())
  const [ref, seen] = useInView<HTMLElement>()
  const { error, fail, setError } = useFailure(onUnauthorized)
  const before = useRef(0)

  const loadDone = useCallback(async () => {
    const [ok, bad] = await Promise.all([
      api.uploads(account.id, { status: 'PUBLISHED', size: 5 }),
      api.uploads(account.id, { status: 'FAILED', size: 5 }),
    ])
    setPublished(ok.items)
    setFailed(bad.items)
    setTotals({ published: ok.total, failed: bad.total })
  }, [account.id])

  const loadOngoing = useCallback(async () => {
    const pages = await Promise.all(ONGOING.map((status) => api.uploads(account.id, { status, size: 20 })))
    const items = pages.flatMap((p) => p.items).sort((a, b) => b.created_at.localeCompare(a.created_at))
    setOngoing(items)
    return pages.reduce((sum, p) => sum + p.total, 0)
  }, [account.id])

  const refresh = useCallback(async () => {
    try {
      const running = await loadOngoing()
      // something finished since the last look: read the finished lists again
      if (running < before.current || before.current === -1) await loadDone()
      before.current = running
      setError('')
    } catch (e) {
      fail(e)
    }
  }, [loadOngoing, loadDone, fail, setError])

  useEffect(() => {
    before.current = -1
    void refresh()
  }, [refresh])

  // every 5 seconds while something is unfinished, slowly otherwise
  const running = ongoing?.length ?? 0
  usePolling(refresh, ongoing === undefined ? null : running > 0 ? 5000 : 30000)

  useEffect(() => {
    if (ongoing) onCounts(account.id, { ongoing: running, published: totals.published, failed: totals.failed })
  }, [account.id, ongoing, running, totals, onCounts])

  const ids = published.map((u) => u.post_id).join(',')
  useEffect(() => {
    if (!seen || !ids || account.platform === 'LINKEDIN') return
    let live = true
    void thumbnails(account).then((map) => live && setPictures(map))
    return () => {
      live = false
    }
  }, [seen, ids, account])

  const { name } = PLATFORMS[account.platform]

  return (
    <article className="card account-card" ref={ref} aria-label={`${name}: ${account.display_name}`}>
      <header className="ac-head">
        <PlatformLogo platform={account.platform} size={36} />
        <div className="who">
          <h2>{account.display_name}</h2>
          <span className="muted">{account.username ?? name}</span>
        </div>
        <span className={`badge ${account.status === 'CONNECTED' ? 'ok' : 'bad'}`}>
          {account.status === 'CONNECTED' ? 'Connected' : 'Expired'}
        </span>
      </header>

      <SignInNote account={account} />

      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}

      <section aria-label="Ongoing">
        <h3>
          <FiLoader aria-hidden="true" /> Ongoing
          {running > 0 && <span className="count">{running}</span>}
        </h3>
        {ongoing === undefined ? (
          <p className="muted">Loading…</p>
        ) : running === 0 ? (
          <p className="muted small">Nothing running.</p>
        ) : (
          <ul className="rows">
            {ongoing.map((u) => (
              <li key={u.upload_id} className="ongoing">
                <div className="row-top">
                  <strong>{POST_TYPE_NAMES[u.post_type]}</strong>
                  <span className="muted small">{timeAgo(u.created_at)}</span>
                </div>
                <StepLine status={u.status} />
              </li>
            ))}
          </ul>
        )}
      </section>

      <section aria-label="Published">
        <h3>
          <FiCheckCircle aria-hidden="true" /> Published
          {totals.published > 0 && <span className="count ok">{totals.published}</span>}
        </h3>
        {published.length === 0 ? (
          <p className="muted small">Nothing published yet.</p>
        ) : (
          <ul className="rows">
            {published.map((u) => {
              const link = u.permalink ?? (u.post_id ? postUrl(u.platform, u.post_id) : undefined)
              return (
                <li key={u.upload_id} className="post">
                  <PostThumb platform={u.platform} src={u.post_id ? pictures.get(u.post_id) : undefined} />
                  <div className="grow">
                    <strong>{POST_TYPE_NAMES[u.post_type]}</strong>
                    <span className="muted small">{timeAgo(u.updated_at)}</span>
                  </div>
                  {link ? (
                    <a className="link-btn" href={link} target="_blank" rel="noreferrer">
                      Open post <FiExternalLink aria-hidden="true" />
                    </a>
                  ) : (
                    <span className="muted small">No link</span>
                  )}
                </li>
              )
            })}
          </ul>
        )}
      </section>

      {failed.length > 0 && (
        <section aria-label="Failed">
          <h3>
            <FiAlertTriangle aria-hidden="true" /> Failed
            <span className="count bad">{totals.failed}</span>
          </h3>
          <ul className="rows">
            {failed.map((u) => (
              <li key={u.upload_id} className="failed-row">
                <div className="row-top">
                  <strong>{POST_TYPE_NAMES[u.post_type]}</strong>
                  <StatusBadge status="FAILED" />
                </div>
                <p className="reason">{u.error?.detail ?? 'No reason given.'}</p>
              </li>
            ))}
          </ul>
        </section>
      )}

      <footer className="ac-foot">
        <button type="button" className="primary" onClick={() => go('upload', account.id)}>
          Upload
        </button>
        <button type="button" onClick={() => go('accounts', account.id)}>
          Posts
        </button>
        <button type="button" className="quiet" onClick={() => go('uploads', account.id)}>
          All uploads
        </button>
      </footer>
    </article>
  )
}
