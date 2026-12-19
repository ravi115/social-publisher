import { useEffect, useRef, type ReactNode } from 'react'
import { FiX } from 'react-icons/fi'

/** A native modal dialog: focus is trapped, Escape closes it. `side` makes it a panel on the right. */
export function Dialog({
  title,
  onClose,
  children,
  side = false,
  footer,
}: {
  title: string
  onClose: () => void
  children: ReactNode
  side?: boolean
  footer?: ReactNode
}) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const dialog = ref.current
    if (dialog && !dialog.open) dialog.showModal()
  }, [])

  return (
    <dialog
      ref={ref}
      className={side ? 'dialog side' : 'dialog'}
      aria-labelledby="dialog-title"
      onClose={onClose}
      onClick={(event) => event.target === ref.current && onClose()}
    >
      <div className="dialog-box">
        <header>
          <h2 id="dialog-title">{title}</h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close">
            <FiX aria-hidden="true" />
          </button>
        </header>
        <div className="dialog-body">{children}</div>
        {footer && <footer>{footer}</footer>}
      </div>
    </dialog>
  )
}

export function Confirm({
  title,
  text,
  action,
  danger = true,
  onConfirm,
  onClose,
}: {
  title: string
  text: string
  action: string
  danger?: boolean
  onConfirm: () => void | Promise<void>
  onClose: () => void
}) {
  return (
    <Dialog
      title={title}
      onClose={onClose}
      footer={
        <>
          <button type="button" onClick={onClose}>
            Cancel
          </button>
          <button
            type="button"
            className={danger ? 'danger solid' : 'primary'}
            onClick={async () => {
              await onConfirm()
              onClose()
            }}
          >
            {action}
          </button>
        </>
      }
    >
      <p>{text}</p>
    </Dialog>
  )
}
