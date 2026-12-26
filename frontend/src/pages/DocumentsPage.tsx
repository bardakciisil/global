import { useCallback, useEffect, useRef, useState, type DragEvent } from 'react'
import { Link } from 'react-router-dom'
import { ExternalLink, FileText, RotateCw, Search, Trash2, Upload } from 'lucide-react'
import { api, errorMessage, openDocument, type Doc, type Page } from '../api'
import { ConfirmDialog, Spinner } from '../components/ui'
import { useWorkspace } from './WorkspaceLayout'

const MAX_BYTES = 25 * 1024 * 1024
const STATUS: Record<Doc['status'], string> = {
  PENDING: 'Uploading', UPLOADED: 'Waiting', EXTRACTING: 'Reading text',
  CHUNKING: 'Preparing', EMBEDDING: 'Indexing', READY: 'Ready', FAILED: 'Failed',
}
const inProgress = (doc: Doc) => doc.status !== 'READY' && doc.status !== 'FAILED'
const formatSize = (bytes: number) => bytes < 1024 * 1024
  ? `${(bytes && Math.max(1, Math.round(bytes / 1024)))} KB`
  : `${(bytes / 1024 / 1024).toFixed(1)} MB`

export default function DocumentsPage() {
  const { workspace, refresh } = useWorkspace()
  const [data, setData] = useState<Page<Doc>>()
  const [page, setPage] = useState(0)
  const [query, setQuery] = useState('')
  const [search, setSearch] = useState('')
  const [uploading, setUploading] = useState<string[]>([])
  const [problems, setProblems] = useState<string[]>([])
  const [dragging, setDragging] = useState(false)
  const [deleting, setDeleting] = useState<Doc | null>(null)
  const fileInput = useRef<HTMLInputElement>(null)
  const latest = useRef(0)

  const load = useCallback(async () => {
    const request = ++latest.current
    try {
      const result = await api.documents(workspace.id, page, search)
      if (request === latest.current) setData(result)
    } catch (e) {
      if (request === latest.current) setProblems([errorMessage(e)])
    }
  }, [workspace.id, page, search])

  useEffect(() => { void load() }, [load])

  useEffect(() => {
    const timer = setTimeout(() => { setSearch(query.trim()); setPage(0) }, 300)
    return () => clearTimeout(timer)
  }, [query])

  // Refresh while something is being processed.
  useEffect(() => {
    if (!data?.items.some(inProgress)) return
    const timer = setTimeout(() => void load(), 2500)
    return () => clearTimeout(timer)
  }, [data, load])

  const upload = async (files: File[]) => {
    const failed: string[] = []
    const accepted = files.filter(file => {
      if (!file.name.toLowerCase().endsWith('.pdf')) failed.push(`${file.name}: only PDF files are supported`)
      else if (file.size > MAX_BYTES) failed.push(`${file.name}: larger than 25 MB`)
      else return true
      return false
    })
    setProblems([...failed])
    setUploading(list => [...list, ...accepted.map(f => f.name)])
    for (const file of accepted) {
      try {
        await api.upload(workspace.id, file)
      } catch (e) {
        failed.push(`${file.name}: ${errorMessage(e)}`)
        setProblems([...failed])
      }
      setUploading(list => { const i = list.indexOf(file.name); return list.filter((_, n) => n !== i) })
      await load()
    }
    if (accepted.length) void refresh()
  }

  const attempt = (action: Promise<unknown>) =>
    action.then(load).catch(e => setProblems([errorMessage(e)]))

  const onDrop = (e: DragEvent) => {
    e.preventDefault()
    setDragging(false)
    void upload([...e.dataTransfer.files])
  }

  const hasReady = data?.items.some(d => d.status === 'READY')

  return (
    <div className="page">
      <header className="page-header">
        <div>
          <h1>Documents</h1>
          <p className="muted">{workspace.name} · {formatSize(workspace.bytesUsed)} used</p>
        </div>
        {hasReady && <Link className="button primary" to={`/w/${workspace.id}/chat`}>Ask a question</Link>}
      </header>

      <button className={`dropzone ${dragging ? 'dragging' : ''}`} onClick={() => fileInput.current!.click()}
        onDragOver={e => { e.preventDefault(); setDragging(true) }}
        onDragLeave={() => setDragging(false)} onDrop={onDrop}>
        <Upload size={22} />
        <strong>Drop PDFs here or click to choose</strong>
        <span className="muted">Up to 25 MB per file</span>
      </button>
      <input ref={fileInput} type="file" accept="application/pdf,.pdf" multiple hidden
        onChange={e => { void upload([...e.target.files!]); e.target.value = '' }} />

      {problems.length > 0 && (
        <ul className="banner" role="alert">{problems.map(p => <li key={p}>{p}</li>)}</ul>
      )}

      {(search || query || (data?.totalItems ?? 0) > 0) && (
        <label className="search">
          <Search size={16} />
          <input type="search" placeholder="Search by name" aria-label="Search documents"
            value={query} onChange={e => setQuery(e.target.value)} />
        </label>
      )}

      {!data && !problems.length && <Spinner />}
      <ul className="documents">
        {uploading.map((name, i) => (
          <li key={`${name}-${i}`} className="document">
            <FileText size={20} />
            <div className="document-info"><span className="ellipsis">{name}</span></div>
            <span className="status busy"><Spinner /> Uploading</span>
          </li>
        ))}
        {data?.items.map(doc => (
          <li key={doc.id} className="document">
            <FileText size={20} />
            <div className="document-info">
              <span className="ellipsis" title={doc.displayName}>{doc.displayName}</span>
              {doc.status === 'FAILED'
                ? <small className="error-text">{doc.errorMessage}</small>
                : <small className="muted">
                    {formatSize(doc.sizeBytes)}
                    {doc.pageCount ? ` · ${doc.pageCount} ${doc.pageCount === 1 ? 'page' : 'pages'}` : ''}
                    {` · ${new Date(doc.createdAt).toLocaleDateString()}`}
                  </small>}
            </div>
            <span className={`status ${doc.status === 'READY' ? 'ready' : doc.status === 'FAILED' ? 'failed' : 'busy'}`}>
              {inProgress(doc) && <Spinner />} {STATUS[doc.status]}
            </span>
            <span className="document-actions">
              {doc.status === 'FAILED' && doc.errorCode === 'PROCESSING_FAILED' && (
                <button className="icon-button" title="Try again" aria-label={`Try ${doc.displayName} again`}
                  onClick={() => void attempt(api.retryDocument(doc.id))}><RotateCw size={16} /></button>
              )}
              <button className="icon-button" title="Open PDF" aria-label={`Open ${doc.displayName}`}
                onClick={() => void attempt(openDocument(doc.id))}><ExternalLink size={16} /></button>
              <button className="icon-button" title="Delete" aria-label={`Delete ${doc.displayName}`}
                onClick={() => setDeleting(doc)}><Trash2 size={16} /></button>
            </span>
          </li>
        ))}
      </ul>
      {data && !data.items.length && !uploading.length && (
        <p className="muted empty">{search ? 'No documents match your search.' : 'No documents yet.'}</p>
      )}

      {data && data.totalPages > 1 && (
        <div className="pager">
          <button className="button" disabled={page === 0} onClick={() => setPage(p => p - 1)}>Previous</button>
          <span className="muted">Page {page + 1} of {data.totalPages}</span>
          <button className="button" disabled={page + 1 >= data.totalPages} onClick={() => setPage(p => p + 1)}>Next</button>
        </div>
      )}

      {deleting && (
        <ConfirmDialog title="Delete this document?" action="Delete document" onClose={() => setDeleting(null)}
          onConfirm={async () => {
            await api.deleteDocument(deleting.id)
            if (data?.items.length === 1 && page > 0) setPage(page - 1)
            else await load()
            void refresh()
          }}>
          “{deleting.displayName}” will no longer be used in answers. This cannot be undone.
        </ConfirmDialog>
      )}
    </div>
  )
}
