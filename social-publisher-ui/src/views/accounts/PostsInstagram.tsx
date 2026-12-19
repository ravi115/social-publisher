import { useCallback, useEffect, useState } from 'react'
import { FiExternalLink } from 'react-icons/fi'
import { api, type Account, type PlatformObject } from '../../api'
import { Empty, ErrorText } from '../../components/Feedback'
import { Pager } from '../../components/Pager'
import { PostThumb } from '../../components/PostThumb'
import { useFailure } from '../../hooks/useData'
import { timeAgo } from '../../lib/format'

const LIMIT = 12
const KIND: Record<string, string> = { REELS: 'Reel', STORY: 'Story', FEED: 'Post', AD: 'Ad' }

/** The account's Instagram posts, newest first, paged with Instagram's own cursor. */
export function InstagramPosts({ account, onUnauthorized }: { account: Account; onUnauthorized: () => void }) {
  const [cursors, setCursors] = useState<(string | undefined)[]>([undefined])
  const [page, setPage] = useState(0)
  const [body, setBody] = useState<PlatformObject>()
  const { error, fail, setError } = useFailure(onUnauthorized)

  const load = useCallback(async () => {
    try {
      setBody(await api.instagramPosts(account.id, LIMIT, cursors[page]))
      setError('')
    } catch (e) {
      fail(e)
    }
  }, [account.id, cursors, page, fail, setError])
  useEffect(() => {
    void load()
  }, [load])

  const next = body?.paging?.next ? (body.paging.cursors?.after as string | undefined) : undefined
  const go = (to: number) => {
    if (to > page && next) setCursors((old) => (old.length > to ? old : [...old, next]))
    setBody(undefined)
    setPage(to)
  }
  const items = (body?.data ?? []) as PlatformObject[]

  return (
    <div>
      <ErrorText>{error}</ErrorText>
      {!body && !error && <p className="muted" role="status">Loading…</p>}
      {body && items.length === 0 && <Empty title="No posts yet" />}
      <ul className="post-list">
        {items.map((post) => (
          <li key={post.id} className="post">
            <PostThumb platform="INSTAGRAM" src={post.thumbnail_url ?? post.media_url} size={64} />
            <div className="grow">
              <strong>{KIND[post.media_product_type] ?? post.media_type ?? 'Post'}</strong>
              <p className="caption">{post.caption || <span className="muted">No caption</span>}</p>
              {post.timestamp && <span className="muted small">{timeAgo(post.timestamp.replace(/([+-]\d\d)(\d\d)$/, '$1:$2'))}</span>}
            </div>
            {post.permalink && (
              <a className="link-btn" href={post.permalink} target="_blank" rel="noreferrer">
                Open <FiExternalLink aria-hidden="true" />
              </a>
            )}
          </li>
        ))}
      </ul>
      {body && <Pager page={page} size={LIMIT} onPage={go} last={!next} />}
    </div>
  )
}
