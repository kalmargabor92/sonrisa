// Basic credentials are kept in memory only (ADR-005); a reload logs the admin out.
let authHeader: string | null = null

export class HttpError extends Error {
  constructor(readonly status: number, message: string) {
    super(message)
  }
}

export function setCredentials(email: string, password: string | null) {
  authHeader = password === null ? null : 'Basic ' + btoa(`${email}:${password}`)
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {}
  if (authHeader) headers.Authorization = authHeader
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) })
  if (!response.ok) {
    const text = await response.text()
    let message = text
    try {
      message = JSON.parse(text).message ?? text
    } catch {
      // plain-text or empty body
    }
    throw new HttpError(response.status, message || `HTTP ${response.status}`)
  }
  return response.status === 204 ? (undefined as T) : ((await response.json()) as T)
}

export const get = <T>(path: string) => request<T>('GET', path)
export const post = <T>(path: string, body?: unknown) => request<T>('POST', path, body)

export function query(params: Record<string, string | number | undefined>): string {
  const entries = Object.entries(params).filter(([, v]) => v !== undefined && v !== '') as [string, string][]
  return entries.length === 0 ? '' : '?' + new URLSearchParams(entries.map(([k, v]) => [k, String(v)])).toString()
}

export interface Page<T> {
  items: T[]
  page: number
  size: number
  total: number
}

export interface Me {
  email: string
  role: 'USER' | 'ADMIN'
}

export interface UserSummary {
  id: string
  email: string
  role: string
  createdAt: string
  ruleCount: number
  channelCount: number
}

export interface Rule {
  id: string
  userId: string
  name: string
  category: string
  condition: Record<string, unknown>
  minSeverity: string | null
  channelIds: string[]
  cooldownSeconds: number
  enabled: boolean
  createdAt: string
  lastFiredAt: string | null
}

export interface ChannelSummary {
  id: string
  type: string
  name: string
  enabled: boolean
}

export interface UserDetail {
  id: string
  email: string
  role: string
  createdAt: string
  rules: Rule[]
  channels: ChannelSummary[]
}

export interface EventRow {
  id: string
  source: string
  externalId: string
  category: string
  title: string
  summary: string | null
  url: string | null
  severity: string
  occurredAt: string
}

export interface Delivery {
  id: string
  eventId: string
  eventTitle: string
  ruleId: string
  ruleName: string
  userId: string
  channelType: string
  status: 'PENDING' | 'SENT' | 'FAILED'
  attempts: number
  lastError: string | null
  createdAt: string
  sentAt: string | null
}

export interface SourceHealth {
  name: string
  enabled: boolean
  pollIntervalSeconds: number | null
  lastSuccessAt: string | null
  lastErrorAt: string | null
  lastError: string | null
  consecutiveErrors: number
  healthy: boolean
  eventsLast24h: number
}
