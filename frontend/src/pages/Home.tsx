import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { api, errorMessage, type User } from '../api'
import { Logo, Spinner } from '../components/ui'
import { LAST_WORKSPACE } from './WorkspaceLayout'

/** Sends returning users to their last workspace and lets new users create the first one. */
export default function Home({ user, onSignOut }: { user: User; onSignOut: () => void }) {
  const navigate = useNavigate()
  const [empty, setEmpty] = useState(false)
  const [name, setName] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api.workspaces().then(list => {
      if (!list.length) return setEmpty(true)
      const last = localStorage.getItem(LAST_WORKSPACE)
      const target = list.find(w => w.id === last) ?? list[0]
      navigate(`/w/${target.id}/chat`, { replace: true })
    }).catch(e => setError(errorMessage(e)))
  }, [navigate])

  const create = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      const workspace = await api.createWorkspace(name.trim())
      navigate(`/w/${workspace.id}/documents`, { replace: true })
    } catch (err) {
      setError(errorMessage(err))
      setBusy(false)
    }
  }

  if (!empty) return <div className="center-page">{error ? <p role="alert">{error}</p> : <Spinner />}</div>

  return (
    <main className="auth">
      <form className="auth-card" onSubmit={create}>
        <Logo />
        <h1>Welcome, {user.fullName.split(' ')[0]}</h1>
        <p className="muted">
          A workspace keeps the documents and chats of one topic together. Create your first one to begin.
        </p>
        <label className="field">
          <span>Workspace name</span>
          <input autoFocus required maxLength={120} placeholder="e.g. Thesis research"
            value={name} onChange={e => setName(e.target.value)} />
        </label>
        {error && <p className="error-text" role="alert">{error}</p>}
        <button className="button primary wide" disabled={busy || !name.trim()}>Create workspace</button>
        <button type="button" className="link-button" onClick={onSignOut}>Sign out</button>
      </form>
    </main>
  )
}
