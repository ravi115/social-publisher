import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { FiEdit2, FiExternalLink, FiTrash2 } from 'react-icons/fi'
import { api, ApiError, type Account, type PlatformObject } from '../../api'
import { Confirm, Dialog } from '../../components/Dialog'
import { Empty, ErrorText } from '../../components/Feedback'
import { Pager } from '../../components/Pager'
import { PostThumb } from '../../components/PostThumb'
import { useFailure } from '../../hooks/useData'
import { timeAgo } from '../../lib/format'

const SIZE = 12

const videoId = (item: PlatformObject): string | undefined =>
  item.snippet?.resourceId?.videoId ?? (typeof item.id === 'string' ? item.id : item.id?.videoId)

/** The channel's videos, with Edit and Delete. */
export function YouTubePosts({ account, onUnauthorized }: { account: Account; onUnauthorized: () => void }) {
  const [tokens, setTokens] = useState<(string | undefined)[]>([undefined])
  const [page, setPage] = useState(0)
  const [body, setBody] = useState<PlatformObject>()
  const [editing, setEditing] = useState<string>()
  const [deleting, setDeleting] = useState<PlatformObject>()
  const { error, fail, setError } = useFailure(onUnauthorized)

  const load = useCallback(async () => {
    try {
      setBody(await api.youtubeVideos(account.id, SIZE, tokens[page]))
      setError('')
    } catch (e) {
      fail(e)
    }
  }, [account.id, tokens, page, fail, setError])
  useEffect(() => {
    void load()
  }, [load])

  const next = body?.nextPageToken as string | undefined
  const go = (to: number) => {
    if (to > page && next) setTokens((old) => (old.length > to ? old : [...old, next]))
    setBody(undefined)
    setPage(to)
  }
  const items = (body?.items ?? []) as PlatformObject[]

  return (
    <div>
      <ErrorText>{error}</ErrorText>
      {!body && !error && <p className="muted" role="status">Loading…</p>}
      {body && items.length === 0 && <Empty title="No videos yet" />}
      <ul className="post-list">
        {items.map((item) => {
          const id = videoId(item)
          const thumbs = item.snippet?.thumbnails
          return (
            <li key={id ?? JSON.stringify(item).slice(0, 40)} className="post">
              <PostThumb platform="YOUTUBE" src={thumbs?.medium?.url ?? thumbs?.default?.url} size={64} />
              <div className="grow">
                <strong>{item.snippet?.title ?? id}</strong>
                <span className="muted small">
                  {item.status?.privacyStatus ? `${item.status.privacyStatus} · ` : ''}
                  {item.snippet?.publishedAt ? timeAgo(item.snippet.publishedAt) : ''}
                </span>
              </div>
              {id && (
                <div className="row-actions">
                  <a className="link-btn" href={`https://www.youtube.com/watch?v=${encodeURIComponent(id)}`} target="_blank" rel="noreferrer">
                    Open <FiExternalLink aria-hidden="true" />
                  </a>
                  <button type="button" onClick={() => setEditing(id)}>
                    <FiEdit2 aria-hidden="true" /> Edit
                  </button>
                  <button type="button" className="danger" onClick={() => setDeleting(item)}>
                    <FiTrash2 aria-hidden="true" /> Delete
                  </button>
                </div>
              )}
            </li>
          )
        })}
      </ul>
      {body && <Pager page={page} size={SIZE} onPage={go} last={!next} />}

      {editing && <EditVideo account={account} id={editing} onClose={() => setEditing(undefined)} onSaved={load} onUnauthorized={onUnauthorized} />}
      {deleting && (
        <Confirm
          title="Delete this video?"
          text={`“${deleting.snippet?.title ?? videoId(deleting)}” is deleted from YouTube for good. This cannot be undone.`}
          action="Delete video"
          onClose={() => setDeleting(undefined)}
          onConfirm={async () => {
            try {
              await api.deleteYoutubeVideo(account.id, videoId(deleting)!)
              await load()
            } catch (e) {
              fail(e)
            }
          }}
        />
      )}
    </div>
  )
}

/** Reads the video first, so the parts that are sent back keep what was already there. */
function EditVideo({
  account,
  id,
  onClose,
  onSaved,
  onUnauthorized,
}: {
  account: Account
  id: string
  onClose: () => void
  onSaved: () => void
  onUnauthorized: () => void
}) {
  const [video, setVideo] = useState<PlatformObject>()
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [tags, setTags] = useState('')
  const [privacy, setPrivacy] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api
      .youtubeVideo(account.id, id)
      .then((body) => {
        const one: PlatformObject = Array.isArray(body.items) ? body.items[0] : body
        setVideo(one ?? {})
        setTitle(one?.snippet?.title ?? '')
        setDescription(one?.snippet?.description ?? '')
        setTags(((one?.snippet?.tags ?? []) as string[]).join(', '))
        setPrivacy(one?.status?.privacyStatus ?? '')
      })
      .catch((e) => (e instanceof ApiError && e.status === 401 ? onUnauthorized() : setError((e as Error).message)))
  }, [account.id, id, onUnauthorized])

  const save = async (event: FormEvent) => {
    event.preventDefault()
    if (!video) return
    setBusy(true)
    setError('')
    const old = video.snippet ?? {}
    // every part sent replaces the old part, so send back the writable fields that were there
    const snippet: PlatformObject = { ...pick(old, ['categoryId', 'defaultLanguage']), title, description }
    const list = tags.split(',').map((t) => t.trim()).filter(Boolean)
    if (list.length) snippet.tags = list
    const body: PlatformObject = { snippet }
    if (privacy) {
      body.status = { ...pick(video.status ?? {}, ['embeddable', 'license', 'publicStatsViewable', 'selfDeclaredMadeForKids']), privacyStatus: privacy }
    }
    try {
      await api.changeYoutubeVideo(account.id, id, body)
      onSaved()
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
      title="Edit video"
      onClose={onClose}
      footer={
        <>
          <button type="button" onClick={onClose}>
            Cancel
          </button>
          <button type="submit" form="edit-video" className="primary" disabled={!video || busy}>
            {busy ? 'Saving…' : 'Save'}
          </button>
        </>
      }
    >
      {!video ? (
        error ? <ErrorText>{error}</ErrorText> : <p className="muted" role="status">Reading the video…</p>
      ) : (
        <form id="edit-video" onSubmit={save}>
          <div className="field">
            <label htmlFor="ev-title">Title</label>
            <input id="ev-title" required maxLength={100} value={title} onChange={(e) => setTitle(e.target.value)} />
          </div>
          <div className="field">
            <label htmlFor="ev-desc">Description</label>
            <textarea id="ev-desc" rows={5} maxLength={5000} value={description} onChange={(e) => setDescription(e.target.value)} />
          </div>
          <div className="field">
            <label htmlFor="ev-tags">Tags</label>
            <input id="ev-tags" value={tags} onChange={(e) => setTags(e.target.value)} aria-describedby="ev-tags-hint" />
            <p id="ev-tags-hint" className="hint">Separated by commas.</p>
          </div>
          {video.status?.privacyStatus && (
            <div className="field">
              <label htmlFor="ev-privacy">Privacy</label>
              <select id="ev-privacy" value={privacy} onChange={(e) => setPrivacy(e.target.value)}>
                <option value="private">Private</option>
                <option value="unlisted">Unlisted</option>
                <option value="public">Public</option>
              </select>
            </div>
          )}
          <ErrorText>{error}</ErrorText>
        </form>
      )}
    </Dialog>
  )
}

function pick(source: PlatformObject, keys: string[]): PlatformObject {
  return Object.fromEntries(keys.filter((k) => source[k] !== undefined).map((k) => [k, source[k]]))
}
