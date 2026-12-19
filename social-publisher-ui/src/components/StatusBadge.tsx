import type { UploadStatus } from '../api'

const TONE: Record<UploadStatus, string> = {
  ACCEPTED: 'info',
  PROCESSING: 'info',
  PUBLISHING: 'warn',
  PUBLISHED: 'ok',
  FAILED: 'bad',
}

const LABEL: Record<UploadStatus, string> = {
  ACCEPTED: 'Accepted',
  PROCESSING: 'Processing',
  PUBLISHING: 'Publishing',
  PUBLISHED: 'Published',
  FAILED: 'Failed',
}

export function StatusBadge({ status }: { status: UploadStatus }) {
  return <span className={`badge ${TONE[status]}`}>{LABEL[status]}</span>
}

export const STEPS: UploadStatus[] = ['ACCEPTED', 'PROCESSING', 'PUBLISHING', 'PUBLISHED']

/** The steps of an upload drawn as a line; a failed upload stops at the step it reached. */
export function StepLine({ status }: { status: UploadStatus }) {
  const reached = status === 'FAILED' ? -1 : STEPS.indexOf(status)
  return (
    <ol className={`steps ${status === 'FAILED' ? 'failed' : ''}`} aria-label={`Progress: ${LABEL[status]}`}>
      {STEPS.map((step, index) => {
        const state = status === 'FAILED' ? 'idle' : index < reached || status === 'PUBLISHED' ? 'done' : index === reached ? 'now' : 'idle'
        return (
          <li key={step} className={state} aria-current={state === 'now' ? 'step' : undefined}>
            <span className="dot" aria-hidden="true" />
            <span className="step-name">{LABEL[step]}</span>
          </li>
        )
      })}
      {status === 'FAILED' && (
        <li className="now bad-step">
          <span className="dot" aria-hidden="true" />
          <span className="step-name">Failed</span>
        </li>
      )}
    </ol>
  )
}
