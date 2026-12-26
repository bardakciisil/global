import { useCallback, useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { ArrowUp, FileText, Square } from 'lucide-react'
import { api, ask, errorMessage, type Citation, type Message } from '../api'
import Answer from '../components/Answer'
import SourcePanel from '../components/SourcePanel'
import { Spinner } from '../components/ui'
import { useWorkspace } from './WorkspaceLayout'

const SUGGESTIONS = [
  'Summarize the main points of my documents',
  'What are the key findings or conclusions?',
  'List the important dates and numbers',
]

export default function ChatPage() {
  const { chatId } = useParams()
  const { workspace, refresh } = useWorkspace()
  const navigate = useNavigate()

  const [messages, setMessages] = useState<Message[]>([])
  const [loading, setLoading] = useState(false)
  const [answering, setAnswering] = useState(false)
  const [error, setError] = useState('')
  const [draft, setDraft] = useState('')
  const [citation, setCitation] = useState<Citation | null>(null)

  /** The running answer; its chat must not be reloaded while it streams. */
  const stream = useRef<{ chatId?: string; controller: AbortController } | null>(null)
  const scroller = useRef<HTMLDivElement>(null)
  const input = useRef<HTMLTextAreaElement>(null)
  const pinned = useRef(true)

  useEffect(() => {
    if (chatId && stream.current?.chatId === chatId) return
    stream.current?.controller.abort()
    stream.current = null
    setAnswering(false)
    setMessages([])
    setCitation(null)
    setError('')
    setLoading(false)
    input.current?.focus()
    if (!chatId) return

    let current = true
    setLoading(true)
    pinned.current = true
    api.messages(chatId)
      .then(list => { if (current) setMessages(list) })
      .catch(e => { if (current) setError(errorMessage(e)) })
      .finally(() => { if (current) setLoading(false) })
    return () => { current = false }
  }, [chatId])

  useEffect(() => () => stream.current?.controller.abort(), [])

  // Follow the answer, unless the user scrolled up to read.
  useEffect(() => {
    const el = scroller.current
    if (el && pinned.current) el.scrollTop = el.scrollHeight
  }, [messages])

  useEffect(() => {
    const el = input.current
    if (!el) return
    el.style.height = 'auto'
    el.style.height = `${Math.min(el.scrollHeight, 200)}px`
  }, [draft])

  const submit = async (text: string) => {
    const question = text.trim()
    if (!question || answering || loading) return

    const run: { chatId?: string; controller: AbortController } = { chatId, controller: new AbortController() }
    stream.current = run
    const active = () => stream.current === run
    const before = messages
    const answerId = crypto.randomUUID()
    const update = (change: (m: Message) => Message) => {
      if (active()) setMessages(list => list.map(m => m.id === answerId ? change(m) : m))
    }

    pinned.current = true
    setError('')
    setDraft('')
    setAnswering(true)
    setMessages([...before,
      { id: crypto.randomUUID(), role: 'USER', content: question, citations: [] },
      { id: answerId, role: 'ASSISTANT', content: '', citations: [] }])

    try {
      if (!run.chatId) {
        const chat = await api.createChat(workspace.id)
        if (!active()) return
        run.chatId = chat.id
        navigate(`/w/${workspace.id}/chat/${chat.id}`, { replace: true })
      }
      await ask(run.chatId, question, run.controller.signal, {
        onSources: citations => update(m => ({ ...m, citations })),
        onToken: token => update(m => ({ ...m, content: m.content + token })),
        onDone: message => update(() => ({ ...message, id: answerId })),
      })
    } catch (e) {
      if (!active()) return
      if (!run.controller.signal.aborted) setError(errorMessage(e))
      // Drop an answer that never started, and give the question back after an error.
      setMessages(list => list.filter(m => m.id !== answerId || m.content))
      if (!run.controller.signal.aborted) setDraft(question)
    } finally {
      if (active()) {
        stream.current = null
        setAnswering(false)
        input.current?.focus()
      }
      void refresh()
    }
  }

  const onSubmit = (e: FormEvent) => { e.preventDefault(); void submit(draft) }
  const onKeyDown = (e: KeyboardEvent) => {
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault()
      void submit(draft)
    }
  }
  const closeSource = useCallback(() => setCitation(null), [])

  return (
    <div className="chat-layout">
      <section className="chat">
        <div className="messages" ref={scroller} onScroll={e => {
          const el = e.currentTarget
          pinned.current = el.scrollHeight - el.scrollTop - el.clientHeight < 80
        }}>
          <div className="messages-inner">
            {loading && <Spinner />}
            {!loading && !messages.length && !chatId && (
              <Welcome hasDocuments={workspace.docCount > 0} wsId={workspace.id} onPick={text => void submit(text)} />
            )}
            {messages.map((m, i) => m.role === 'USER'
              ? <div key={m.id} className="message user"><p>{m.content}</p></div>
              : (
                <div key={m.id} className="message assistant">
                  {m.content
                    ? <Answer content={m.content} citations={m.citations} onCite={setCitation} />
                    : <p className="thinking"><Spinner /> Searching your documents…</p>}
                  {!(answering && i === messages.length - 1) &&
                    <Sources message={m} selected={citation} onCite={setCitation} />}
                </div>
              ))}
          </div>
        </div>

        <form className="composer" onSubmit={onSubmit}>
          {error && <p className="error-text" role="alert">{error}</p>}
          <div className="composer-box">
            <textarea ref={input} rows={1} maxLength={4000} value={draft} aria-label="Your question"
              placeholder="Ask about your documents…"
              onChange={e => setDraft(e.target.value)} onKeyDown={onKeyDown} />
            {answering
              ? <button type="button" className="send" aria-label="Stop answering"
                  onClick={() => stream.current?.controller.abort()}><Square size={14} fill="currentColor" /></button>
              : <button className="send" aria-label="Send" disabled={!draft.trim() || loading}><ArrowUp size={18} /></button>}
          </div>
          <p className="hint">Answers come from your documents. Check the sources for important facts.</p>
        </form>
      </section>
      {citation && <SourcePanel citation={citation} onClose={closeSource} />}
    </div>
  )
}

function Welcome({ hasDocuments, wsId, onPick }: { hasDocuments: boolean; wsId: string; onPick: (text: string) => void }) {
  if (!hasDocuments) {
    return (
      <div className="welcome">
        <h1>Start with a document</h1>
        <p className="muted">Upload one or more PDFs to this workspace, then ask anything about them.</p>
        <Link className="button primary" to={`/w/${wsId}/documents`}><FileText size={16} /> Upload documents</Link>
      </div>
    )
  }
  return (
    <div className="welcome">
      <h1>What would you like to know?</h1>
      <p className="muted">Every answer links to the page it came from.</p>
      <div className="suggestions">
        {SUGGESTIONS.map(s => <button key={s} className="button" onClick={() => onPick(s)}>{s}</button>)}
      </div>
    </div>
  )
}

function Sources({ message, selected, onCite }: {
  message: Message; selected: Citation | null; onCite: (c: Citation) => void
}) {
  // While stopped early, only list the sources the visible text mentions.
  const used = message.citations.filter(c => new RegExp(`\\[[\\d,\\s]*\\b${c.index}\\b[\\d,\\s]*\\]`).test(message.content))
  if (!used.length) return null
  return (
    <div className="sources" aria-label="Sources">
      {used.map(c => (
        <button key={c.index} className={`source-chip ${c === selected ? 'selected' : ''}`} onClick={() => onCite(c)}>
          <span className="cite static">{c.index}</span>
          <span className="ellipsis">{c.documentName}</span>
          {c.pageNumber && <span className="muted">p. {c.pageNumber}</span>}
        </button>
      ))}
    </div>
  )
}
