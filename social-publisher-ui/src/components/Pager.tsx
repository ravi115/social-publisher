export function Pager({
  page,
  size,
  total,
  onPage,
  last,
}: {
  page: number
  size: number
  total?: number
  onPage: (page: number) => void
  /** When the total is not known (cursor paging), whether this is the last page. */
  last?: boolean
}) {
  const lastPage = total !== undefined ? page >= Math.ceil(total / size) - 1 : !!last
  const from = total === 0 ? 0 : page * size + 1
  return (
    <nav className="pager" aria-label="Pages">
      {total !== undefined && (
        <span className="muted">
          {from}–{Math.min(total, (page + 1) * size)} of {total}
        </span>
      )}
      <button type="button" disabled={page === 0} onClick={() => onPage(page - 1)}>
        Previous
      </button>
      <button type="button" disabled={lastPage} onClick={() => onPage(page + 1)}>
        Next
      </button>
    </nav>
  )
}
