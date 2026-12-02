import { useState, type FormEvent } from 'react'
import { HttpError, Me, get, setCredentials } from './api'
import { Deliveries, Events, Rules, Simulator, Sources, Users } from './views'

const TABS = ['Users', 'Rules', 'Events', 'Deliveries', 'Sources', 'Simulator'] as const
type Tab = (typeof TABS)[number]

export function App() {
  const [me, setMe] = useState<Me | null>(null)
  const [tab, setTab] = useState<Tab>('Users')

  if (!me) return <Login onLogin={setMe} />

  const logout = () => {
    setCredentials('', null)
    setMe(null)
  }

  return (
    <div className="app">
      <header>
        <strong>Sonrisa admin</strong>
        <nav>
          {TABS.map((t) => (
            <button key={t} className={t === tab ? 'active' : ''} onClick={() => setTab(t)}>
              {t}
            </button>
          ))}
        </nav>
        <span className="who">
          {me.email} <button onClick={logout}>Log out</button>
        </span>
      </header>
      <main>
        {tab === 'Users' && <Users />}
        {tab === 'Rules' && <Rules />}
        {tab === 'Events' && <Events />}
        {tab === 'Deliveries' && <Deliveries />}
        {tab === 'Sources' && <Sources />}
        {tab === 'Simulator' && <Simulator />}
      </main>
    </div>
  )
}

function Login({ onLogin }: { onLogin: (me: Me) => void }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    setCredentials(email, password)
    try {
      const me = await get<Me>('/api/auth/me')
      if (me.role !== 'ADMIN') {
        setCredentials('', null)
        setError('This account is not an admin.')
        return
      }
      onLogin(me)
    } catch (err) {
      setCredentials('', null)
      setError(err instanceof HttpError && err.status === 401 ? 'Invalid credentials.' : String(err))
    }
  }

  return (
    <form className="login" onSubmit={submit}>
      <h1>Sonrisa admin</h1>
      <label>
        Email <input value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="username" />
      </label>
      <label>
        Password <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" />
      </label>
      <button type="submit">Log in</button>
      {error && <p className="error">{error}</p>}
    </form>
  )
}
