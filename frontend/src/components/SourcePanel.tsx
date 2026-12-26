import { useEffect, useState } from 'react'
import { ExternalLink, X } from 'lucide-react'
import { errorMessage, openDocument, type Citation } from '../api'

export default function SourcePanel({ citation, onClose }: { citation: Citation; onClose: () => void }) {
  const [error, setError] = useState('')

  useEffect(() => {
    setError('')
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [citation, onClose])

  return (
    <aside className="source-panel" aria-label="Source">
      <header>
        <span className="cite static">{citation.index}</span>
        <h2>Source</h2>
        <button className="icon-button" onClick={onClose} aria-label="Close source"><X size={18} /></button>
      </header>
      <div className="source-meta">
        <strong>{citation.documentName}</strong>
        {citation.pageNumber && <span className="muted">Page {citation.pageNumber}</span>}
      </div>
      <blockquote>{citation.snippet}</blockquote>
      {error && <p className="error-text" role="alert">{error}</p>}
      <button className="button" onClick={() =>
        openDocument(citation.documentId, citation.pageNumber).catch(e => setError(errorMessage(e)))}>
        <ExternalLink size={16} /> Open PDF{citation.pageNumber ? ` at page ${citation.pageNumber}` : ''}
      </button>
    </aside>
  )
}
