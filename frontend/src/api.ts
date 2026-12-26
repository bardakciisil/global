export interface User { id: string; email: string; fullName: string; guest: boolean }
export interface Workspace {
  id: string; name: string; description: string | null
  docCount: number; chatCount: number; bytesUsed: number
}
export type DocumentStatus =
  'PENDING' | 'UPLOADED' | 'EXTRACTING' | 'CHUNKING' | 'EMBEDDING' | 'READY' | 'FAILED'
export interface Doc {
  id: string; displayName: string; sizeBytes: number; status: DocumentStatus
  pageCount: number | null; errorCode: string | null; errorMessage: string | null; createdAt: string
}
export interface Page<T> { items: T[]; page: number; size: number; totalItems: number; totalPages: number }
export interface Chat { id: string; title: string; lastMessageAt: string }
export interface Citation {
  index: number; documentId: string; documentName: string; pageNumber: number | null; snippet: string
}
export interface Message { id: string; role: 'USER' | 'ASSISTANT'; content: string; citations: Citation[] }

const TOKEN_KEY = 'producting.token'
export const token = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (value: string) => localStorage.setItem(TOKEN_KEY, value),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

export class ApiError extends Error {
  constructor(message: string, readonly status: number) { super(message) }
}

/** Fired when the session is no longer valid. */
export const SESSION_EXPIRED = 'producting:session-expired'

async function send(path: string, init: RequestInit = {}): Promise<Response> {
  const headers = new Headers(init.headers)
  const current = token.get()
  if (current) headers.set('Authorization', `Bearer ${current}`)
  if (typeof init.body === 'string') headers.set('Content-Type', 'application/json')

  let response: Response
  try {
    response = await fetch(`/api/v1${path}`, { ...init, headers })
  } catch (e) {
    if (e instanceof DOMException && e.name === 'AbortError') throw e
    throw new ApiError('Cannot reach the server. Check your connection.', 0)
  }
  if (response.ok) return response

  if (response.status === 401 && current) window.dispatchEvent(new Event(SESSION_EXPIRED))
  const body = await response.json().catch(() => null)
  throw new ApiError(body?.error?.message ?? 'The server is not available right now.', response.status)
}

async function call<T>(method: string, path: string, body?: unknown): Promise<T> {
  const response = await send(path, {
    method,
    body: body === undefined ? undefined : body instanceof FormData ? body : JSON.stringify(body),
  })
  return (await response.json()).data as T
}

type Auth = { accessToken: string; user: User }

export const api = {
  login: (email: string, password: string) => call<Auth>('POST', '/auth/login', { email, password }),
  register: (fullName: string, email: string, password: string) =>
    call<Auth>('POST', '/auth/register', { fullName, email, password }),
  guest: () => call<Auth>('POST', '/auth/guest'),
  options: () => call<{ demo: boolean }>('GET', '/auth/options'),
  me: () => call<User>('GET', '/users/me'),

  workspaces: () => call<Workspace[]>('GET', '/workspaces'),
  createWorkspace: (name: string) => call<Workspace>('POST', '/workspaces', { name }),
  renameWorkspace: (id: string, name: string) => call<Workspace>('PATCH', `/workspaces/${id}`, { name }),
  deleteWorkspace: (id: string) => call<void>('DELETE', `/workspaces/${id}`),

  documents: (wsId: string, page: number, q: string, size = 20) =>
    call<Page<Doc>>('GET', `/workspaces/${wsId}/documents?${new URLSearchParams({
      page: String(page), size: String(size), sort: 'createdAt,desc', q,
    })}`),
  upload: (wsId: string, file: File) => {
    const form = new FormData()
    form.append('file', file)
    return call<Doc>('POST', `/workspaces/${wsId}/documents`, form)
  },
  retryDocument: (id: string) => call<Doc>('POST', `/documents/${id}/retry`),
  deleteDocument: (id: string) => call<void>('DELETE', `/documents/${id}`),
  documentUrl: (id: string) => call<{ url: string }>('GET', `/documents/${id}/download`),

  chats: (wsId: string) => call<Chat[]>('GET', `/workspaces/${wsId}/chats`),
  createChat: (wsId: string) => call<Chat>('POST', `/workspaces/${wsId}/chats`),
  renameChat: (id: string, title: string) => call<Chat>('PATCH', `/chats/${id}`, { title }),
  deleteChat: (id: string) => call<void>('DELETE', `/chats/${id}`),
  messages: (chatId: string) => call<Message[]>('GET', `/chats/${chatId}/messages`),
}

interface AskHandlers {
  onSources: (sources: Citation[]) => void
  onToken: (text: string) => void
  onDone: (message: Message) => void
}

/** Sends a question and reads the server-sent events of the answer. */
export async function ask(chatId: string, content: string, signal: AbortSignal, on: AskHandlers) {
  const response = await send(`/chats/${chatId}/messages`, {
    method: 'POST', body: JSON.stringify({ content }), signal,
  })
  const reader = response.body!.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  let finished = false

  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += value
    const events = buffer.split('\n\n')
    buffer = events.pop()!
    for (const event of events) {
      let name = ''
      let data = ''
      for (const line of event.split('\n')) {
        if (line.startsWith('event:')) name = line.slice(6).trim()
        else if (line.startsWith('data:')) data += line.slice(5)
      }
      if (!data) continue
      const payload = JSON.parse(data)
      if (name === 'sources') on.onSources(payload)
      else if (name === 'token') on.onToken(payload.text)
      else if (name === 'done') { finished = true; on.onDone(payload) }
      else if (name === 'error') throw new ApiError(payload.message, 500)
    }
  }
  if (!finished) throw new ApiError('The answer was interrupted. Please try again.', 0)
}

/** Opens the PDF, at a page if given. The tab is opened first so popup blockers allow it. */
export async function openDocument(id: string, page?: number | null) {
  const tab = window.open('about:blank', '_blank')
  if (tab) tab.opener = null
  try {
    const { url } = await api.documentUrl(id)
    const target = page ? `${url}#page=${page}` : url
    if (tab) tab.location.href = target
    else window.location.href = target
  } catch (e) {
    tab?.close()
    throw e
  }
}

export const errorMessage = (e: unknown) => e instanceof Error ? e.message : 'Something went wrong'
