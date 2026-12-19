import { useMemo, useState, type FormEvent } from 'react'
import { api, ApiError, type Account } from '../../api'
import { ErrorText } from '../../components/Feedback'
import { build, fieldFromProblem, initialValues, type Errors, type Value, type Values } from './body'
import { FieldInput } from './FieldInput'
import type { PostForm as Form } from './forms'

/** One form for one post type. Mounted fresh for each account and type. */
export function PostForm({
  account,
  form,
  onUnauthorized,
  onAccepted,
}: {
  account: Account
  form: Form
  onUnauthorized: () => void
  onAccepted: (uploadId: string) => void
}) {
  const [values, setValues] = useState<Values>(() => initialValues(form))
  const [extra, setExtra] = useState('')
  const [errors, setErrors] = useState<Errors>({})
  const [problem, setProblem] = useState('')
  const [busy, setBusy] = useState(false)
  const [showMore, setShowMore] = useState(false)

  const main = useMemo(() => form.fields.filter((f) => !f.more), [form])
  const more = useMemo(() => form.fields.filter((f) => f.more), [form])

  const change = (path: string, value: Value) => setValues((old) => ({ ...old, [path]: value }))

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setProblem('')
    const { body, query, errors: found } = build(form, values, extra)
    setErrors(found)
    if (Object.keys(found).length) {
      if (found.__extra) setShowMore(true)
      else if (more.some((f) => found[f.path])) setShowMore(true)
      return
    }
    setBusy(true)
    try {
      const accepted = await api.publish(account.id, form.path, body, query)
      onAccepted(accepted.upload_id)
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) return onUnauthorized()
      const detail = (e as Error).message
      setProblem(detail)
      if (e instanceof ApiError && e.status === 400) {
        const path = fieldFromProblem(form, detail)
        if (path) setErrors({ [path]: detail })
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate className="post-form">
      {form.note && <p className="note">{form.note}</p>}
      {main.map((field) => (
        <FieldInput key={field.path} field={field} value={values[field.path]} error={errors[field.path]} onChange={(v) => change(field.path, v)} />
      ))}

      <details open={showMore} onToggle={(e) => setShowMore(e.currentTarget.open)} className="more">
        <summary>More</summary>
        {more.map((field) => (
          <FieldInput key={field.path} field={field} value={values[field.path]} error={errors[field.path]} onChange={(v) => change(field.path, v)} />
        ))}
        <div className={`field ${errors.__extra ? 'has-error' : ''}`}>
          <label htmlFor="extra-json">Extra fields (JSON)</label>
          <textarea
            id="extra-json"
            rows={4}
            spellCheck={false}
            className="mono"
            placeholder='{ "location_id": "123" }'
            value={extra}
            onChange={(e) => setExtra(e.target.value)}
            aria-describedby="extra-hint"
            aria-invalid={errors.__extra ? true : undefined}
          />
          <p id="extra-hint" className="hint">
            Any other field the platform accepts. It is merged into the request and wins over the fields above.
          </p>
          <ErrorText>{errors.__extra}</ErrorText>
        </div>
      </details>

      <ErrorText>{problem}</ErrorText>
      <div className="actions">
        <button className="primary" disabled={busy}>
          {busy ? 'Sending…' : 'Upload'}
        </button>
      </div>
    </form>
  )
}
