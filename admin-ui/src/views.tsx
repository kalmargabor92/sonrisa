import { useCallback, useEffect, useState, type ChangeEvent, type FormEvent } from 'react'
import { Delivery, EventRow, Page, Rule, SourceHealth, UserDetail, UserSummary, get, post, query } from './api'

/** Loads [path] whenever it changes; `reload` refetches (after resend, inject). */
function useData<T>(path: string) {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<string | null>(null)
  const load = useCallback(() => {
    setError(null)
    get<T>(path).then(setData).catch((e) => setError(String(e.message ?? e)))
  }, [path])
  useEffect(load, [load])
  return { data, error, reload: load }
}

const time = (iso: string | null) => (iso ? iso.replace('T', ' ').replace(/\.\d+Z$|Z$/, ' UTC') : '–')

function Pager({ page, size, total, onPage }: { page: number; size: number; total: number; onPage: (p: number) => void }) {
  const last = Math.max(0, Math.ceil(total / size) - 1)
  return (
    <div className="pager">
      <button disabled={page === 0} onClick={() => onPage(page - 1)}>
        ‹ Prev
      </button>
      <span>
        page {page + 1} / {last + 1} · {total} total
      </span>
      <button disabled={page >= last} onClick={() => onPage(page + 1)}>
        Next ›
      </button>
    </div>
  )
}

function Status({ error }: { error: string | null }) {
  return error ? <p className="error">{error}</p> : <p>Loading…</p>
}

export function Users() {
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState<string | null>(null)
  const { data, error } = useData<Page<UserSummary>>(`/api/admin/users${query({ page })}`)
  if (!data) return <Status error={error} />
  return (
    <section>
      <h2>Users</h2>
      <table>
        <thead>
          <tr><th>Email</th><th>Role</th><th>Created</th><th>Rules</th><th>Channels</th></tr>
        </thead>
        <tbody>
          {data.items.map((u) => (
            <tr key={u.id} className={u.id === selected ? 'selected clickable' : 'clickable'} onClick={() => setSelected(u.id)}>
              <td>{u.email}</td><td>{u.role}</td><td>{time(u.createdAt)}</td><td>{u.ruleCount}</td><td>{u.channelCount}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <Pager {...data} onPage={setPage} />
      {selected && <UserDetailView id={selected} />}
    </section>
  )
}

function UserDetailView({ id }: { id: string }) {
  const { data, error } = useData<UserDetail>(`/api/admin/users/${id}`)
  if (!data) return <Status error={error} />
  return (
    <div className="detail">
      <h3>{data.email}</h3>
      <h4>Channels</h4>
      <table>
        <thead><tr><th>Name</th><th>Type</th><th>Enabled</th></tr></thead>
        <tbody>
          {data.channels.map((c) => (
            <tr key={c.id}><td>{c.name}</td><td>{c.type}</td><td>{c.enabled ? 'yes' : 'no'}</td></tr>
          ))}
        </tbody>
      </table>
      <h4>Rules</h4>
      <RuleTable rules={data.rules} />
    </div>
  )
}

function RuleTable({ rules, showUser = false }: { rules: Rule[]; showUser?: boolean }) {
  return (
    <table>
      <thead>
        <tr>
          {showUser && <th>User</th>}<th>Name</th><th>Category</th><th>Condition</th><th>Min severity</th><th>Channels</th><th>Enabled</th><th>Last fired</th>
        </tr>
      </thead>
      <tbody>
        {rules.map((r) => (
          <tr key={r.id}>
            {showUser && <td className="mono">{r.userId}</td>}
            <td>{r.name}</td><td>{r.category}</td><td className="mono">{JSON.stringify(r.condition)}</td>
            <td>{r.minSeverity ?? '–'}</td><td>{r.channelIds.length}</td><td>{r.enabled ? 'yes' : 'no'}</td><td>{time(r.lastFiredAt)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

export function Rules() {
  const [page, setPage] = useState(0)
  const { data, error } = useData<Page<Rule>>(`/api/admin/rules${query({ page })}`)
  if (!data) return <Status error={error} />
  return (
    <section>
      <h2>Rules</h2>
      <RuleTable rules={data.items} showUser />
      <Pager {...data} onPage={setPage} />
    </section>
  )
}

export function Events() {
  const [page, setPage] = useState(0)
  const [category, setCategory] = useState('')
  const [source, setSource] = useState('')
  const { data, error } = useData<Page<EventRow>>(`/api/admin/events${query({ page, category, source })}`)
  return (
    <section>
      <h2>Events</h2>
      <div className="filters">
        <select value={category} onChange={(e) => { setCategory(e.target.value); setPage(0) }}>
          <option value="">All categories</option>
          <option>EARTHQUAKE</option><option>MARKET</option><option>NEWS</option>
        </select>
        <input placeholder="Source, e.g. SIMULATOR" value={source} onChange={(e) => { setSource(e.target.value); setPage(0) }} />
      </div>
      {!data ? <Status error={error} /> : (
        <>
          <table>
            <thead><tr><th>Occurred</th><th>Source</th><th>Category</th><th>Severity</th><th>Title</th></tr></thead>
            <tbody>
              {data.items.map((e) => (
                <tr key={e.id}>
                  <td>{time(e.occurredAt)}</td><td>{e.source}</td><td>{e.category}</td><td>{e.severity}</td>
                  <td>{e.url ? <a href={e.url} target="_blank" rel="noreferrer">{e.title}</a> : e.title}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pager {...data} onPage={setPage} />
        </>
      )}
    </section>
  )
}

export function Deliveries() {
  const [page, setPage] = useState(0)
  const [status, setStatus] = useState('')
  const [channelType, setChannelType] = useState('')
  const [message, setMessage] = useState<string | null>(null)
  const { data, error, reload } = useData<Page<Delivery>>(`/api/admin/deliveries${query({ page, status, channelType })}`)

  // AC-29.1 / AC-29.2: only FAILED rows get the button; the server also rejects others with 409.
  const resend = async (d: Delivery) => {
    setMessage(null)
    try {
      const updated = await post<Delivery>(`/api/admin/deliveries/${d.id}/resend`)
      setMessage(`Resent: now ${updated.status}${updated.lastError ? ` (${updated.lastError})` : ''}`)
    } catch (e) {
      setMessage(`Resend failed: ${e instanceof Error ? e.message : String(e)}`)
    }
    reload()
  }

  return (
    <section>
      <h2>Deliveries</h2>
      <div className="filters">
        <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0) }}>
          <option value="">All statuses</option>
          <option>PENDING</option><option>SENT</option><option>FAILED</option>
        </select>
        <input placeholder="Channel type, e.g. EMAIL" value={channelType} onChange={(e) => { setChannelType(e.target.value.toUpperCase()); setPage(0) }} />
        <button onClick={reload}>Refresh</button>
      </div>
      {message && <p className="info">{message}</p>}
      {!data ? <Status error={error} /> : (
        <>
          <table>
            <thead>
              <tr><th>Created</th><th>Event</th><th>Rule</th><th>User</th><th>Channel</th><th>Status</th><th>Attempts</th><th>Last error</th><th></th></tr>
            </thead>
            <tbody>
              {data.items.map((d) => (
                <tr key={d.id}>
                  <td>{time(d.createdAt)}</td><td>{d.eventTitle}</td><td>{d.ruleName}</td><td className="mono">{d.userId}</td>
                  <td>{d.channelType}</td><td className={`status ${d.status}`}>{d.status}</td><td>{d.attempts}</td><td>{d.lastError ?? ''}</td>
                  <td>{d.status === 'FAILED' && <button onClick={() => resend(d)}>Resend</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pager {...data} onPage={setPage} />
        </>
      )}
    </section>
  )
}

export function Sources() {
  const { data, error, reload } = useData<SourceHealth[]>('/api/admin/sources')
  if (!data) return <Status error={error} />
  return (
    <section>
      <h2>Source health</h2>
      <button onClick={reload}>Refresh</button>
      {data.length === 0 && <p>No source has reported yet. Inject an event in the Simulator tab.</p>}
      <table>
        <thead>
          <tr><th>Name</th><th>Enabled</th><th>Poll interval</th><th>Last success</th><th>Last error</th><th>Errors in a row</th><th>Events 24h</th><th>Health</th></tr>
        </thead>
        <tbody>
          {data.map((s) => (
            <tr key={s.name}>
              <td>{s.name}</td><td>{s.enabled ? 'yes' : 'no'}</td><td>{s.pollIntervalSeconds ? `${s.pollIntervalSeconds}s` : 'push'}</td>
              <td>{time(s.lastSuccessAt)}</td><td>{s.lastError ? `${time(s.lastErrorAt)}: ${s.lastError}` : '–'}</td>
              <td>{s.consecutiveErrors}</td><td>{s.eventsLast24h}</td>
              <td className={s.healthy ? 'status SENT' : 'status FAILED'}>{s.healthy ? 'healthy' : 'UNHEALTHY'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </section>
  )
}

export function Simulator() {
  const [form, setForm] = useState({ category: 'EARTHQUAKE', title: 'M 7.1 - Simulated quake', severity: 'CRITICAL', magnitude: '7.1', latitude: '', longitude: '', symbol: '', windowMinutes: '', changePct: '', summary: '' })
  const [result, setResult] = useState<string | null>(null)
  const set = (key: keyof typeof form) => (e: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => setForm({ ...form, [key]: e.target.value })
  const num = (v: string) => (v === '' ? undefined : Number(v))

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setResult(null)
    try {
      const created = await post<EventRow>('/api/admin/simulator/events', {
        category: form.category,
        title: form.title,
        summary: form.summary || undefined,
        severity: form.severity,
        magnitude: num(form.magnitude),
        latitude: num(form.latitude),
        longitude: num(form.longitude),
        symbol: form.symbol || undefined,
        windowMinutes: num(form.windowMinutes),
        changePct: num(form.changePct),
      })
      setResult(`Injected event ${created.id} (source ${created.source}). The matcher picks it up within ~10 s.`)
    } catch (err) {
      setResult(`Failed: ${err instanceof Error ? err.message : String(err)}`)
    }
  }

  return (
    <section>
      <h2>Simulator (US-14)</h2>
      <form className="sim" onSubmit={submit}>
        <label>Category
          <select value={form.category} onChange={set('category')}><option>EARTHQUAKE</option><option>MARKET</option><option>NEWS</option></select>
        </label>
        <label>Title <input value={form.title} onChange={set('title')} /></label>
        <label>Summary <input value={form.summary} onChange={set('summary')} /></label>
        <label>Severity
          <select value={form.severity} onChange={set('severity')}><option>LOW</option><option>MEDIUM</option><option>HIGH</option><option>CRITICAL</option></select>
        </label>
        {form.category === 'EARTHQUAKE' && (
          <>
            <label>Magnitude <input value={form.magnitude} onChange={set('magnitude')} /></label>
            <label>Latitude <input value={form.latitude} onChange={set('latitude')} /></label>
            <label>Longitude <input value={form.longitude} onChange={set('longitude')} /></label>
          </>
        )}
        {form.category === 'MARKET' && (
          <>
            <label>Symbol <input value={form.symbol} onChange={set('symbol')} /></label>
            <label>Window (min) <input value={form.windowMinutes} onChange={set('windowMinutes')} /></label>
            <label>Change % <input value={form.changePct} onChange={set('changePct')} /></label>
          </>
        )}
        <button type="submit">Inject event</button>
      </form>
      {result && <p className="info">{result}</p>}
    </section>
  )
}
