import type { Field, PostForm } from './forms'

export type Row = Record<string, string>
export type Value = string | boolean | Row[]
export type Values = Record<string, Value>
export type Errors = Record<string, string>

export const emptyRow = (field: Field): Row =>
  Object.fromEntries((field.columns ?? []).map((c) => [c.key, c.kind === 'select' ? (c.options?.[0]?.value ?? '') : '']))

export function initialValues(form: PostForm): Values {
  const values: Values = {}
  for (const field of form.fields) {
    if (field.kind === 'checkbox') values[field.path] = false
    else if (field.kind === 'rows') values[field.path] = Array.from({ length: field.min ?? 1 }, () => emptyRow(field))
    else values[field.path] = field.default ?? ''
  }
  return values
}

export function setPath(target: Record<string, unknown>, path: string, value: unknown) {
  const parts = path.split('.')
  let node = target
  for (const part of parts.slice(0, -1)) {
    node = (node[part] ??= {}) as Record<string, unknown>
  }
  node[parts[parts.length - 1]] = value
}

/** Extra fields win over the form's, key by key, all the way down. */
export function deepMerge(base: Record<string, unknown>, extra: Record<string, unknown>): Record<string, unknown> {
  const out = { ...base }
  for (const [key, value] of Object.entries(extra)) {
    const old = out[key]
    out[key] =
      value && old && typeof value === 'object' && typeof old === 'object' && !Array.isArray(value) && !Array.isArray(old)
        ? deepMerge(old as Record<string, unknown>, value as Record<string, unknown>)
        : value
  }
  return out
}

export const isHttps = (text: string) => {
  try {
    return new URL(text).protocol === 'https:'
  } catch {
    return false
  }
}

const filledRows = (field: Field, rows: Row[]) =>
  rows.filter((row) => (field.columns ?? []).some((c) => c.kind !== 'select' && row[c.key]?.trim()))

/** Checks the form on our side (only what the contract says is required) and builds the body and query. */
export function build(form: PostForm, values: Values, extraText: string) {
  const errors: Errors = {}
  const body: Record<string, unknown> = {}
  const query: Record<string, boolean | string> = {}

  for (const field of form.fields) {
    const value = values[field.path]
    let out: unknown

    if (field.kind === 'rows') {
      const rows = filledRows(field, value as Row[])
      for (const row of rows) {
        for (const column of field.columns ?? []) {
          if (column.required && !row[column.key]?.trim()) errors[field.path] = `Fill in the ${column.label.toLowerCase()} of every row.`
          if (column.kind === 'url' && row[column.key]?.trim() && !isHttps(row[column.key].trim())) errors[field.path] = 'Each link must start with https://.'
        }
      }
      if (field.required && rows.length < (field.min ?? 1)) errors[field.path] = `Add at least ${field.min ?? 1}.`
      out = rows.length ? rows.map((row) => field.build?.(Object.fromEntries(Object.entries(row).map(([k, v]) => [k, v.trim()])))) : undefined
    } else if (field.kind === 'checkbox') {
      out = value === true ? true : undefined
    } else {
      const text = String(value ?? '').trim()
      if (field.required && !text) errors[field.path] = `${field.label} is required.`
      if (text && field.kind === 'url' && !isHttps(text)) errors[field.path] = 'A public link starting with https:// is needed.'
      if (text && field.max && text.length > field.max) errors[field.path] = `At most ${field.max} characters.`
      if (!text) out = undefined
      else if (field.kind === 'number') {
        out = Number(text)
        if (Number.isNaN(out)) errors[field.path] = 'Enter a number.'
      } else if (field.kind === 'tags') out = text.split(',').map((t) => t.trim()).filter(Boolean)
      else if (field.kind === 'select' && field.asBoolean) out = text === 'true'
      else out = text
    }

    if (out === undefined) continue
    if (field.query) query[field.path] = out as boolean
    else setPath(body, field.path, out)
  }

  if (form.oneOf) {
    const filled = form.oneOf.filter((path) => String(values[path] ?? '').trim())
    if (filled.length !== 1) errors[form.oneOf[0]] = 'Fill in exactly one of the image link and the video link.'
  }

  let merged = body
  if (extraText.trim()) {
    try {
      const extra: unknown = JSON.parse(extraText)
      if (!extra || typeof extra !== 'object' || Array.isArray(extra)) throw new Error()
      merged = deepMerge(body, extra as Record<string, unknown>)
    } catch {
      errors.__extra = 'Extra fields must be a JSON object, for example { "location_id": "123" }.'
    }
  }
  return { body: merged, query, errors }
}

/** A 400 names the field it refused; point at that field when we know it. */
export function fieldFromProblem(form: PostForm, detail: string): string | undefined {
  const text = detail.toLowerCase()
  return form.fields.find((f) => text.includes(f.path.toLowerCase()) || text.includes(f.path.split('.').pop()!.toLowerCase()))?.path
}
