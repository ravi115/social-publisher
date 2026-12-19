import { useCallback, useState } from 'react'
import { FiAlertCircle, FiCheckCircle, FiClock, FiUsers } from 'react-icons/fi'
import { api } from '../../api'
import { Empty, Loading, StatCard } from '../../components/Feedback'
import { useData } from '../../hooks/useData'
import type { Go } from '../../App'
import { AccountCard, type Counts } from './AccountCard'

const load = () => api.accounts()

export function Home({ onUnauthorized, go }: { onUnauthorized: () => void; go: Go }) {
  const { data: accounts, error } = useData(load, onUnauthorized)
  const [counts, setCounts] = useState<Record<string, Counts>>({})
  const onCounts = useCallback((id: string, next: Counts) => {
    setCounts((old) => {
      const was = old[id]
      return was && was.ongoing === next.ongoing && was.published === next.published && was.failed === next.failed ? old : { ...old, [id]: next }
    })
  }, [])

  if (!accounts) return <Loading error={error} />
  const sum = (key: keyof Counts) => Object.values(counts).reduce((total, c) => total + c[key], 0)

  return (
    <>
      <div className="stats" aria-label="Totals">
        <StatCard tone="purple" icon={<FiUsers />} label="Connected accounts" value={accounts.length} foot={<>Across all platforms</>} />
        <StatCard tone="orange" icon={<FiClock />} label="In progress" value={sum('ongoing')} foot={<>Refreshes every 5 s while running</>} />
        <StatCard tone="green" icon={<FiCheckCircle />} label="Published" value={sum('published')} foot={<>All time</>} />
        <StatCard tone="red" icon={<FiAlertCircle />} label="Failed" value={sum('failed')} foot={<>Open a card for the reason</>} />
      </div>

      {accounts.length === 0 ? (
        <div className="card pad">
          <Empty title="No account is connected yet">
            Connect a YouTube, LinkedIn or Instagram account to start publishing.
          </Empty>
          <button type="button" className="primary" onClick={() => go('accounts')}>
            Connect an account
          </button>
        </div>
      ) : (
        <div className="account-grid">
          {accounts.map((account) => (
            <AccountCard key={account.id} account={account} go={go} onCounts={onCounts} onUnauthorized={onUnauthorized} />
          ))}
        </div>
      )}
    </>
  )
}
