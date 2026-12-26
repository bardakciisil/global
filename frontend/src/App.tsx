import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { ApiError, SESSION_EXPIRED, api, errorMessage, token, type User } from './api'
import { Spinner } from './components/ui'
import AuthPage from './pages/AuthPage'
import ChatPage from './pages/ChatPage'
import DocumentsPage from './pages/DocumentsPage'
import Home from './pages/Home'
import WorkspaceLayout from './pages/WorkspaceLayout'

const AUTH_PATHS = ['/login', '/register']

// Shared, so that rendering twice never creates two guests.
let startingGuest: Promise<User> | null = null
function startGuest() {
  startingGuest ??= api.guest()
    .then(({ accessToken, user }) => { token.set(accessToken); return user })
    .finally(() => { startingGuest = null })
  return startingGuest
}

export default function App() {
  const navigate = useNavigate()
  const onAuthPage = AUTH_PATHS.includes(useLocation().pathname)
  const [demo, setDemo] = useState<boolean>()
  const [user, setUser] = useState<User | null>(null)
  const [restoring, setRestoring] = useState(!!token.get())
  const [error, setError] = useState('')

  const signOut = useCallback(() => { token.clear(); setUser(null) }, [])

  useEffect(() => {
    window.addEventListener(SESSION_EXPIRED, signOut)
    api.options().then(o => setDemo(o.demo)).catch(e => setError(errorMessage(e)))
    if (token.get()) {
      // An invalid session is handled by the event; other errors must not sign the user out.
      api.me().then(setUser)
        .catch(e => {
          if (e instanceof ApiError && e.status === 404) signOut()
          else if (token.get()) setError(errorMessage(e))
        })
        .finally(() => setRestoring(false))
    }
    return () => window.removeEventListener(SESSION_EXPIRED, signOut)
  }, [signOut])

  const needsGuest = !!demo && !restoring && !user && !onAuthPage
  useEffect(() => {
    if (needsGuest) startGuest().then(setUser).catch(e => setError(errorMessage(e)))
  }, [needsGuest])

  if (error) {
    return (
      <div className="center-page">
        <p role="alert">{error}</p>
        <button className="button primary" onClick={() => window.location.reload()}>Try again</button>
        {!onAuthPage && <Link to="/login" onClick={() => setError('')}>Sign in</Link>}
      </div>
    )
  }
  if (restoring || demo === undefined || needsGuest) return <div className="center-page"><Spinner /></div>

  const onAuth = (accessToken: string, signedIn: User) => {
    token.set(accessToken)
    setUser(signedIn)
    navigate('/', { replace: true })
  }
  const authRoutes = (
    <>
      <Route path="/register" element={<AuthPage key="register" mode="register" demo={demo} onAuth={onAuth} />} />
      <Route path="/login" element={<AuthPage key="login" mode="login" demo={demo} onAuth={onAuth} />} />
    </>
  )

  if (!user) {
    return <Routes>{authRoutes}<Route path="*" element={<Navigate to="/login" replace />} /></Routes>
  }

  const leave = () => { navigate('/login', { replace: true }); signOut() }
  return (
    <Routes>
      {user.guest && authRoutes}
      <Route path="/" element={<Home key={user.id} user={user} onSignOut={leave} />} />
      <Route path="/w/:wsId" element={<WorkspaceLayout user={user} onSignOut={leave} />}>
        <Route index element={<Navigate to="chat" replace />} />
        <Route path="chat/:chatId?" element={<ChatPage />} />
        <Route path="documents" element={<DocumentsPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
