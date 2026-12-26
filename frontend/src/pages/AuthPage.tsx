import { useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { api, errorMessage, type User } from '../api'
import { Logo } from '../components/ui'

interface Props { mode: 'login' | 'register'; demo: boolean; onAuth: (accessToken: string, user: User) => void }

export default function AuthPage({ mode, demo, onAuth }: Props) {
  const registering = mode === 'register'
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      const result = registering
        ? await api.register(fullName.trim(), email, password)
        : await api.login(email, password)
      onAuth(result.accessToken, result.user)
    } catch (err) {
      setError(errorMessage(err))
      setBusy(false)
    }
  }

  return (
    <main className="auth">
      <form className="auth-card" onSubmit={submit}>
        <Logo />
        <h1>{registering ? 'Create your account' : 'Welcome back'}</h1>
        <p className="muted">Ask questions about your PDFs and get answers with sources.</p>

        {registering && (
          <label className="field">
            <span>Full name</span>
            <input autoFocus required maxLength={120} autoComplete="name"
              value={fullName} onChange={e => setFullName(e.target.value)} />
          </label>
        )}
        <label className="field">
          <span>Email</span>
          <input type="email" autoFocus={!registering} required autoComplete="email"
            value={email} onChange={e => setEmail(e.target.value)} />
        </label>
        <label className="field">
          <span>Password</span>
          <input type="password" required minLength={registering ? 8 : undefined} maxLength={72}
            autoComplete={registering ? 'new-password' : 'current-password'}
            value={password} onChange={e => setPassword(e.target.value)} />
          {registering && <small className="muted">At least 8 characters</small>}
        </label>

        {error && <p className="error-text" role="alert">{error}</p>}
        <button className="button primary wide" disabled={busy}>
          {busy ? 'Please wait…' : registering ? 'Create account' : 'Sign in'}
        </button>
        <p className="auth-switch">
          {registering ? 'Already have an account? ' : 'New here? '}
          <Link to={registering ? '/login' : '/register'}>{registering ? 'Sign in' : 'Create an account'}</Link>
          {demo && <> · <Link to="/">Use the demo</Link></>}
        </p>
      </form>
    </main>
  )
}
