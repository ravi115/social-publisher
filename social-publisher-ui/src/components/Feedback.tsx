import type { ReactNode } from 'react'

export function ErrorText({ children }: { children: ReactNode }) {
  return children ? (
    <p className="error" role="alert">
      {children}
    </p>
  ) : null
}

export function Loading({ error, what = 'Loading' }: { error?: string; what?: string }) {
  return error ? <ErrorText>{error}</ErrorText> : <p className="muted" role="status">{what}…</p>
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="empty">
      <strong>{title}</strong>
      {children && <p className="muted">{children}</p>}
    </div>
  )
}

/** A card with a coloured, raised header, as in the Material Dashboard look. */
export function ColorCard({
  tone,
  title,
  subtitle,
  actions,
  footer,
  children,
}: {
  tone: 'purple' | 'orange' | 'green' | 'red' | 'cyan'
  title: ReactNode
  subtitle?: ReactNode
  actions?: ReactNode
  footer?: ReactNode
  children: ReactNode
}) {
  return (
    <section className="card color-card">
      <div className={`card-head ${tone}`}>
        <div>
          <h2>{title}</h2>
          {subtitle && <p>{subtitle}</p>}
        </div>
        {actions && <div className="head-actions">{actions}</div>}
      </div>
      <div className="card-body">{children}</div>
      {footer && <div className="card-foot">{footer}</div>}
    </section>
  )
}

export function StatCard({
  tone,
  icon,
  label,
  value,
  foot,
}: {
  tone: 'purple' | 'orange' | 'green' | 'red' | 'cyan'
  icon: ReactNode
  label: string
  value: ReactNode
  foot?: ReactNode
}) {
  return (
    <div className="card stat">
      <div className={`tile ${tone}`} aria-hidden="true">
        {icon}
      </div>
      <div className="stat-main">
        <span className="stat-label">{label}</span>
        <span className="stat-value">{value}</span>
      </div>
      {foot && <div className="card-foot">{foot}</div>}
    </div>
  )
}
