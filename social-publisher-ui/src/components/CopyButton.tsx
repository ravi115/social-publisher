import { useState } from 'react'
import { FiCheck, FiCopy } from 'react-icons/fi'

export function CopyButton({ text, label = 'Copy' }: { text: string; label?: string }) {
  const [done, setDone] = useState(false)
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(text)
      setDone(true)
      window.setTimeout(() => setDone(false), 1500)
    } catch {
      /* clipboard blocked: the text is still selectable */
    }
  }
  return (
    <button type="button" className="icon-btn small" onClick={copy} aria-label={done ? 'Copied' : label} title={done ? 'Copied' : label}>
      {done ? <FiCheck aria-hidden="true" /> : <FiCopy aria-hidden="true" />}
    </button>
  )
}

/** A block of code or a command with a copy button. */
export function CodeBlock({ text, label }: { text: string; label: string }) {
  return (
    <div className="code-block">
      <pre tabIndex={0} aria-label={label}>
        <code>{text}</code>
      </pre>
      <CopyButton text={text} label={`Copy ${label}`} />
    </div>
  )
}
