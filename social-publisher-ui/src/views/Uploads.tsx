import { useCallback, useEffect, useMemo, useState } from 'react'
import { FiExternalLink } from 'react-icons/fi'
import {
  api,
  type Account,
  type Platform,
  type PostType,
  type Upload,
  type UploadQuery,
  type UploadStatus,
} from '../api'
import { Empty, ErrorText, Loading } from '../components/Feedback'
import { Pager } from '../components/Pager'
import { PlatformLogo } from '../components/PlatformLogo'
import { StatusBadge } from '../components/StatusBadge'
import { useData, useFailure, usePolling } from '../hooks/useData'
import { timeAgo } from '../lib/format'
import { PLATFORM_LIST, PLATFORMS, POST_TYPE_NAMES, postUrl } from '../lib/platforms'
import type { Go } from '../App'
import { UploadPanel } from './UploadPanel'

const STATUSES: UploadStatus[] = ['ACCEPTED', 'PROCESSING', 'PUBLISHING', 'PUBLISHED', 'FAILED']
const TYPES = Object.keys(POST_TYPE_NAMES) as PostType[]
const SIZE = 25
const MAX = 200 // the API's largest page

interface Row {
  upload: Upload
  account: Account
}

/** One account's page, or (all accounts) the newest uploads of every account merged by time. */
async function loadRows(accounts: Account[], accountId: string, filters: UploadQuery, page: number) {
  if (accountId !== 'all') {
    const account = accounts.find((a) => a.id === accountId)!
    const result = await api.uploads(account.id, { ...filters, page, size: SIZE })
    return { rows: result.items.map((upload) => ({ upload, account })), total: result.total }
  }
  const wanted = Math.min((page + 1) * SIZE, MAX)
  const pages = await Promise.all(
    accounts.filter((a) => !filters.platform || a.platform === filters.platform).map(async (account) => ({ account, result: await api.uploads(account.id, { ...filters, page: 0, size: wanted }) })),
  )
  const all: Row[] = pages.flatMap(({ account, result }) => result.items.map((upload) => ({ upload, account })))
  all.sort((a, b) => b.upload.created_at.localeCompare(a.upload.created_at))
  return { rows: all.slice(page * SIZE, (page + 1) * SIZE), total: pages.reduce((sum, p) => sum + p.result.total, 0) }
}

const loadAccounts = () => api.accounts()

export function Uploads({ onUnauthorized, accountId, go }: { onUnauthorized: () => void; accountId?: string; go: Go }) {
  const { data: accounts, error } = useData(loadAccounts, onUnauthorized)
  if (!accounts) return <Loading error={error} />
  if (accounts.length === 0) {
    return (
      <div className="card pad">
        <Empty title="No account is connected yet">Uploads are listed per connected account.</Empty>
      </div>
    )
  }
  return <Table accounts={accounts} initial={accountId} onUnauthorized={onUnauthorized} go={go} />
}

function Table({ accounts, initial, onUnauthorized, go }: { accounts: Account[]; initial?: string; onUnauthorized: () => void; go: Go }) {
  const [account, setAccount] = useState(initial && accounts.some((a) => a.id === initial) ? initial : 'all')
  const [status, setStatus] = useState<UploadStatus | ''>('')
  const [platform, setPlatform] = useState<Platform | ''>('')
  const [type, setType] = useState<PostType | ''>('')
  const [page, setPage] = useState(0)
  const [result, setResult] = useState<{ rows: Row[]; total: number }>()
  const [open, setOpen] = useState<Row>()
  const { error, fail, setError } = useFailure(onUnauthorized)

  const filters = useMemo<UploadQuery>(
    () => ({ status: status || undefined, platform: platform || undefined, post_type: type || undefined }),
    [status, platform, type],
  )

  const load = useCallback(async () => {
    try {
      setResult(await loadRows(accounts, account, filters, page))
      setError('')
    } catch (e) {
      fail(e)
    }
  }, [accounts, account, filters, page, fail, setError])

  useEffect(() => {
    void load()
  }, [load])
  const running = result?.rows.some((r) => r.upload.status !== 'PUBLISHED' && r.upload.status !== 'FAILED')
  usePolling(load, running ? 5000 : null)

  const filter = (change: () => void) => {
    change()
    setPage(0)
  }
  const choosePlatform = (next: Platform | '') =>
    filter(() => {
      setPlatform(next)
      // An account of another platform no longer fits: go back to every account of this one.
      if (next && accounts.find((a) => a.id === account)?.platform !== next) setAccount('all')
    })
  const all = account === 'all'
  const beyond = all && (page + 1) * SIZE > MAX

  return (
    <section className="card color-card">
      <div className="card-head orange">
        <div>
          <h2>Uploads</h2>
          <p>Newest first. Select a row for its steps and details.</p>
        </div>
        <div className="tabs" role="tablist" aria-label="Platform">
          {(['', ...PLATFORM_LIST] as const).map((p) => (
            <button key={p || 'all'} type="button" role="tab" aria-selected={platform === p} onClick={() => choosePlatform(p)}>
              {p ? PLATFORMS[p].name : 'All'}
            </button>
          ))}
        </div>
      </div>
      <div className="card-body">
        <div className="filters">
          <div>
            <label htmlFor="f-account">Account</label>
            <select id="f-account" value={account} onChange={(e) => filter(() => setAccount(e.target.value))}>
              <option value="all">All accounts</option>
              {accounts.filter((a) => !platform || a.platform === platform).map((a) => (
                <option key={a.id} value={a.id}>
                  {a.display_name} ({PLATFORMS[a.platform].name})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="f-status">Status</label>
            <select id="f-status" value={status} onChange={(e) => filter(() => setStatus(e.target.value as UploadStatus | ''))}>
              <option value="">Any</option>
              {STATUSES.map((s) => (
                <option key={s} value={s}>
                  {s.charAt(0) + s.slice(1).toLowerCase()}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="f-type">Type</label>
            <select id="f-type" value={type} onChange={(e) => filter(() => setType(e.target.value as PostType | ''))}>
              <option value="">Any</option>
              {TYPES.map((t) => (
                <option key={t} value={t}>
                  {POST_TYPE_NAMES[t]}
                </option>
              ))}
            </select>
          </div>
        </div>

        <ErrorText>{error}</ErrorText>
        {!result ? (
          <p className="muted" role="status">Loading…</p>
        ) : result.rows.length === 0 ? (
          <Empty title="No uploads match">Change the filters, or upload something.</Empty>
        ) : (
          <div className="table-wrap">
            <table>
              <caption className="sr-only">Uploads</caption>
              <thead>
                <tr>
                  <th scope="col">Platform</th>
                  {all && <th scope="col">Account</th>}
                  <th scope="col">Type</th>
                  <th scope="col">Status</th>
                  <th scope="col">Post</th>
                  <th scope="col">When</th>
                </tr>
              </thead>
              <tbody>
                {result.rows.map((row) => {
                  const { upload } = row
                  const link = upload.permalink ?? (upload.post_id ? postUrl(upload.platform, upload.post_id) : undefined)
                  return (
                    <tr key={upload.upload_id}>
                      <td>
                        <button type="button" className="row-open" onClick={() => setOpen(row)} aria-label={`Open ${POST_TYPE_NAMES[upload.post_type]} upload on ${PLATFORMS[upload.platform].name}, ${upload.status.toLowerCase()}`}>
                          <PlatformLogo platform={upload.platform} size={24} />
                          <span>{PLATFORMS[upload.platform].name}</span>
                        </button>
                      </td>
                      {all && <td data-label="Account">{row.account.display_name}</td>}
                      <td data-label="Type">{POST_TYPE_NAMES[upload.post_type]}</td>
                      <td data-label="Status">
                        <StatusBadge status={upload.status} />
                      </td>
                      <td data-label="Post">
                        {link ? (
                          <a href={link} target="_blank" rel="noreferrer">
                            {upload.post_id ?? 'Open'} <FiExternalLink aria-hidden="true" />
                          </a>
                        ) : upload.post_id ? (
                          <code>{upload.post_id}</code>
                        ) : (
                          <span className="muted">–</span>
                        )}
                      </td>
                      <td data-label="When">
                        <time dateTime={upload.created_at}>{timeAgo(upload.created_at)}</time>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
        {result && (
          <>
            <Pager page={page} size={SIZE} total={result.total} onPage={setPage} />
            {beyond && <p className="muted small">Showing the newest {MAX} per account when all accounts are mixed; pick one account to see more.</p>}
          </>
        )}
      </div>
      {open && <UploadPanel account={open.account} upload={open.upload} onClose={() => setOpen(undefined)} onUnauthorized={onUnauthorized} go={go} />}
    </section>
  )
}
