import { useId } from 'react'
import { FiPlus, FiTrash2 } from 'react-icons/fi'
import { emptyRow, isHttps, type Row, type Value } from './body'
import type { Field, RowColumn } from './forms'

function Preview({ kind, url }: { kind?: Field['media']; url: string }) {
  if (!kind || !isHttps(url)) return null
  if (kind === 'image') return <img className="preview" src={url} alt="Preview of the linked image" loading="lazy" referrerPolicy="no-referrer" />
  if (kind === 'video') return <video className="preview" src={url} controls preload="metadata" aria-label="Preview of the linked video" />
  return (
    <a className="muted small" href={url} target="_blank" rel="noreferrer">
      Open the file in a new tab
    </a>
  )
}

export function FieldInput({
  field,
  value,
  error,
  onChange,
}: {
  field: Field
  value: Value
  error?: string
  onChange: (value: Value) => void
}) {
  const id = useId()
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const describedBy = [field.hint ? hintId : '', error ? errorId : ''].filter(Boolean).join(' ') || undefined
  const common = { id, 'aria-describedby': describedBy, 'aria-invalid': error ? true : undefined, 'aria-required': field.required || undefined }

  let control
  switch (field.kind) {
    case 'textarea':
      control = <textarea {...common} rows={4} value={value as string} onChange={(e) => onChange(e.target.value)} />
      break
    case 'select':
      control = (
        <select {...common} value={value as string} onChange={(e) => onChange(e.target.value)}>
          {!field.default && <option value="">Not set</option>}
          {field.options?.map((o) => (
            <option key={o.value} value={o.value}>
              {o.label}
            </option>
          ))}
        </select>
      )
      break
    case 'checkbox':
      return (
        <div className="field">
          <label className="check">
            <input {...common} type="checkbox" checked={value as boolean} onChange={(e) => onChange(e.target.checked)} />
            {field.label}
          </label>
          {field.hint && (
            <p id={hintId} className="hint">
              {field.hint}
            </p>
          )}
        </div>
      )
    case 'rows':
      return <Rows field={field} rows={value as Row[]} error={error} onChange={onChange} />
    default:
      control = (
        <input
          {...common}
          type={field.kind === 'url' ? 'url' : field.kind === 'number' ? 'number' : 'text'}
          inputMode={field.kind === 'url' ? 'url' : undefined}
          autoComplete="off"
          spellCheck={false}
          placeholder={field.kind === 'url' ? 'https://…' : undefined}
          value={value as string}
          onChange={(e) => onChange(e.target.value)}
        />
      )
  }

  const length = field.max && typeof value === 'string' ? value.length : undefined
  return (
    <div className={`field ${error ? 'has-error' : ''}`}>
      <label htmlFor={id}>
        {field.label}
        {field.required && <span className="req"> (required)</span>}
      </label>
      {control}
      {field.hint && (
        <p id={hintId} className="hint">
          {field.hint}
          {length !== undefined && length > 0 && ` ${length}/${field.max}`}
        </p>
      )}
      {error && (
        <p id={errorId} className="error" role="alert">
          {error}
        </p>
      )}
      {field.media && typeof value === 'string' && <Preview kind={field.media} url={value.trim()} />}
    </div>
  )
}

function Cell({ column, label, value, onChange }: { column: RowColumn; label: string; value: string; onChange: (v: string) => void }) {
  return column.kind === 'select' ? (
    <select aria-label={label} value={value} onChange={(e) => onChange(e.target.value)}>
      {column.options?.map((o) => (
        <option key={o.value} value={o.value}>
          {o.label}
        </option>
      ))}
    </select>
  ) : (
    <input
      aria-label={label}
      type={column.kind === 'url' ? 'url' : 'text'}
      placeholder={column.kind === 'url' ? 'https://…' : column.label}
      autoComplete="off"
      spellCheck={false}
      value={value}
      onChange={(e) => onChange(e.target.value)}
    />
  )
}

function Rows({ field, rows, error, onChange }: { field: Field; rows: Row[]; error?: string; onChange: (rows: Row[]) => void }) {
  const set = (index: number, key: string, text: string) => onChange(rows.map((row, i) => (i === index ? { ...row, [key]: text } : row)))
  const min = field.min ?? 1
  return (
    <fieldset className={`field rows ${error ? 'has-error' : ''}`}>
      <legend>
        {field.label}
        {field.required && <span className="req"> (required)</span>}
      </legend>
      {field.hint && <p className="hint">{field.hint}</p>}
      {rows.map((row, index) => (
        <div className="row-inputs" key={index}>
          <span className="row-no" aria-hidden="true">
            {index + 1}
          </span>
          {(field.columns ?? []).map((column) => (
            <Cell
              key={column.key}
              column={column}
              label={`${field.label} ${index + 1}: ${column.label}`}
              value={row[column.key] ?? ''}
              onChange={(text) => set(index, column.key, text)}
            />
          ))}
          <button
            type="button"
            className="icon-btn small"
            disabled={rows.length <= min}
            onClick={() => onChange(rows.filter((_, i) => i !== index))}
            aria-label={`Remove ${field.label.toLowerCase()} ${index + 1}`}
          >
            <FiTrash2 aria-hidden="true" />
          </button>
        </div>
      ))}
      <button type="button" disabled={rows.length >= (field.maxRows ?? 20)} onClick={() => onChange([...rows, emptyRow(field)])}>
        <FiPlus aria-hidden="true" /> Add
      </button>
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
    </fieldset>
  )
}
