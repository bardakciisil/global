import { useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react'
import { errorMessage } from '../api'
import logo from '../logo.svg'

export const Spinner = () => <span className="spinner" role="status" aria-label="Loading" />

export function Logo() {
  return (
    <span className="logo">
      <img src={logo} alt="" width={26} height={26} /> Producting
    </span>
  )
}

function Dialog({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null)
  useEffect(() => {
    const dialog = ref.current!
    if (!dialog.open) dialog.showModal()
  }, [])
  return (
    <dialog ref={ref} className="dialog" aria-label={title} onClose={onClose}
      onClick={e => { if (e.target === ref.current) onClose() }}>
      <div className="dialog-body">
        <h2>{title}</h2>
        {children}
      </div>
    </dialog>
  )
}

/** Runs the action and shows its error inside the dialog. */
function useAction(action: () => Promise<void>, onClose: () => void) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const run = async () => {
    setBusy(true)
    setError('')
    try {
      await action()
      onClose()
    } catch (e) {
      setError(errorMessage(e))
      setBusy(false)
    }
  }
  return { busy, error, run }
}

interface NameDialogProps {
  title: string; label: string; initial?: string; action: string
  onSubmit: (name: string) => Promise<void>; onClose: () => void
}

export function NameDialog({ title, label, initial = '', action, onSubmit, onClose }: NameDialogProps) {
  const [name, setName] = useState(initial)
  const { busy, error, run } = useAction(() => onSubmit(name.trim()), onClose)
  const submit = (e: FormEvent) => { e.preventDefault(); void run() }
  return (
    <Dialog title={title} onClose={onClose}>
      <form onSubmit={submit}>
        <label className="field">
          <span>{label}</span>
          <input autoFocus required maxLength={120} value={name} onChange={e => setName(e.target.value)} />
        </label>
        {error && <p className="error-text" role="alert">{error}</p>}
        <div className="dialog-actions">
          <button type="button" className="button" onClick={onClose}>Cancel</button>
          <button className="button primary" disabled={busy || !name.trim()}>{action}</button>
        </div>
      </form>
    </Dialog>
  )
}

interface ConfirmDialogProps {
  title: string; children: ReactNode; action: string
  onConfirm: () => Promise<void>; onClose: () => void
}

export function ConfirmDialog({ title, children, action, onConfirm, onClose }: ConfirmDialogProps) {
  const { busy, error, run } = useAction(onConfirm, onClose)
  return (
    <Dialog title={title} onClose={onClose}>
      <p className="muted">{children}</p>
      {error && <p className="error-text" role="alert">{error}</p>}
      <div className="dialog-actions">
        <button className="button" autoFocus onClick={onClose}>Cancel</button>
        <button className="button danger" disabled={busy} onClick={() => void run()}>{action}</button>
      </div>
    </Dialog>
  )
}
