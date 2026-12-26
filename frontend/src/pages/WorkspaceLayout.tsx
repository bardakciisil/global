import { useCallback, useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate, useOutletContext, useParams } from 'react-router-dom'
import { FileText, LogOut, Menu, Pencil, Plus, SquarePen, Trash2 } from 'lucide-react'
import { api, errorMessage, type Chat, type User, type Workspace } from '../api'
import { ConfirmDialog, Logo, NameDialog, Spinner } from '../components/ui'

export const LAST_WORKSPACE = 'producting.workspace'

interface Context { workspace: Workspace; refresh: () => Promise<void> }
export const useWorkspace = () => useOutletContext<Context>()

type Open =
  | { kind: 'create' } | { kind: 'rename' } | { kind: 'delete' }
  | { kind: 'renameChat'; chat: Chat } | { kind: 'deleteChat'; chat: Chat }

export default function WorkspaceLayout({ user, onSignOut }: { user: User; onSignOut: () => void }) {
  const { wsId = '', chatId } = useParams()
  const navigate = useNavigate()
  const location = useLocation()
  const [workspaces, setWorkspaces] = useState<Workspace[]>()
  const [chats, setChats] = useState<Chat[]>([])
  const [error, setError] = useState('')
  const [menuOpen, setMenuOpen] = useState(false)
  const [dialog, setDialog] = useState<Open | null>(null)

  const refresh = useCallback(async () => {
    try {
      const list = await api.workspaces()
      if (!list.some(w => w.id === wsId)) return navigate('/', { replace: true })
      setChats(await api.chats(wsId))
      setWorkspaces(list)
      setError('')
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [wsId, navigate])

  useEffect(() => {
    localStorage.setItem(LAST_WORKSPACE, wsId)
    setChats([])
    void refresh()
  }, [wsId, refresh])
  useEffect(() => setMenuOpen(false), [location.pathname])

  const workspace = workspaces?.find(w => w.id === wsId)
  if (!workspace) {
    return <div className="center-page">{error ? <p role="alert">{error}</p> : <Spinner />}</div>
  }

  const close = () => setDialog(null)

  return (
    <div className="app">
      <header className="topbar">
        <button className="icon-button" onClick={() => setMenuOpen(true)} aria-label="Open menu"><Menu size={20} /></button>
        <Logo />
      </header>
      {menuOpen && <div className="backdrop" onClick={() => setMenuOpen(false)} />}

      <nav className={`sidebar ${menuOpen ? 'open' : ''}`} aria-label="Main">
        <Logo />

        <div className="workspace-picker">
          <select aria-label="Workspace" value={wsId} onChange={e => navigate(`/w/${e.target.value}/chat`)}>
            {workspaces!.map(w => <option key={w.id} value={w.id}>{w.name}</option>)}
          </select>
          <button className="icon-button" title="Rename workspace" aria-label="Rename workspace"
            onClick={() => setDialog({ kind: 'rename' })}><Pencil size={15} /></button>
          <button className="icon-button" title="Delete workspace" aria-label="Delete workspace"
            onClick={() => setDialog({ kind: 'delete' })}><Trash2 size={15} /></button>
          <button className="icon-button" title="New workspace" aria-label="New workspace"
            onClick={() => setDialog({ kind: 'create' })}><Plus size={17} /></button>
        </div>

        <NavLink className="nav-item" to={`/w/${wsId}/documents`}>
          <FileText size={17} /> Documents <span className="count">{workspace.docCount}</span>
        </NavLink>
        <NavLink className="nav-item" to={`/w/${wsId}/chat`} end><SquarePen size={17} /> New chat</NavLink>

        <h2 className="nav-heading">Chats</h2>
        <ul className="chat-list">
          {!chats.length && <li className="muted empty">Your chats will appear here.</li>}
          {chats.map(chat => (
            <li key={chat.id}>
              <NavLink className="nav-item" to={`/w/${wsId}/chat/${chat.id}`} title={chat.title}>
                <span className="ellipsis">{chat.title}</span>
              </NavLink>
              <span className="row-actions">
                <button className="icon-button" aria-label={`Rename ${chat.title}`}
                  onClick={() => setDialog({ kind: 'renameChat', chat })}><Pencil size={14} /></button>
                <button className="icon-button" aria-label={`Delete ${chat.title}`}
                  onClick={() => setDialog({ kind: 'deleteChat', chat })}><Trash2 size={14} /></button>
              </span>
            </li>
          ))}
        </ul>

        {user.guest ? (
          <footer className="guest">
            <p className="muted">You are using the demo. Your files and chats are private and are deleted after 24 hours.</p>
            <Link className="button" to="/register">Create account</Link>
            <Link to="/login">Sign in</Link>
          </footer>
        ) : <footer className="user">
          <div className="ellipsis">
            <strong>{user.fullName}</strong>
            <span className="muted">{user.email}</span>
          </div>
          <button className="icon-button" onClick={onSignOut} title="Sign out" aria-label="Sign out"><LogOut size={17} /></button>
        </footer>}
      </nav>

      <main className="content">
        {error && <p className="banner" role="alert">{error}</p>}
        <Outlet key={wsId} context={{ workspace, refresh } satisfies Context} />
      </main>

      {dialog?.kind === 'create' && (
        <NameDialog title="New workspace" label="Name" action="Create" onClose={close}
          onSubmit={async name => navigate(`/w/${(await api.createWorkspace(name)).id}/documents`)} />
      )}
      {dialog?.kind === 'rename' && (
        <NameDialog title="Rename workspace" label="Name" initial={workspace.name} action="Save" onClose={close}
          onSubmit={async name => { await api.renameWorkspace(wsId, name); await refresh() }} />
      )}
      {dialog?.kind === 'delete' && (
        <ConfirmDialog title={`Delete “${workspace.name}”?`} action="Delete workspace" onClose={close}
          onConfirm={async () => { await api.deleteWorkspace(wsId); navigate('/') }}>
          All its documents and chats will be deleted. This cannot be undone.
        </ConfirmDialog>
      )}
      {dialog?.kind === 'renameChat' && (
        <NameDialog title="Rename chat" label="Title" initial={dialog.chat.title} action="Save" onClose={close}
          onSubmit={async title => { await api.renameChat(dialog.chat.id, title); await refresh() }} />
      )}
      {dialog?.kind === 'deleteChat' && (
        <ConfirmDialog title="Delete this chat?" action="Delete chat" onClose={close}
          onConfirm={async () => {
            await api.deleteChat(dialog.chat.id)
            if (dialog.chat.id === chatId) navigate(`/w/${wsId}/chat`)
            await refresh()
          }}>
          “{dialog.chat.title}” will be deleted. Your documents stay.
        </ConfirmDialog>
      )}
    </div>
  )
}
