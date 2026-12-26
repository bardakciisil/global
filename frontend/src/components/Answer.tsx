import { memo } from 'react'
import Markdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import type { Citation } from '../api'

interface Props { content: string; citations: Citation[]; onCite: (citation: Citation) => void }

/** Turns [1] and [1, 3] into links that the renderer below shows as citation buttons. */
function linkCitations(text: string, citations: Citation[]) {
  const known = new Set(citations.map(c => c.index))
  return text.replace(/\[(\d{1,3}(?:\s*,\s*\d{1,3})*)\](?!\()/g, (marker, list: string) => {
    const numbers = list.split(',').map(Number)
    return numbers.every(n => known.has(n)) ? numbers.map(n => `[${n}](#cite-${n})`).join('') : marker
  })
}

export default memo(function Answer({ content, citations, onCite }: Props) {
  return (
    <div className="prose">
      <Markdown
        remarkPlugins={[remarkGfm]}
        // Answers quote uploaded files, so never let them load remote images.
        disallowedElements={['img']}
        components={{
          a({ href, children }) {
            if (href?.startsWith('#cite-')) {
              const citation = citations.find(c => c.index === Number(href.slice(6)))
              if (!citation) return <>{children}</>
              const place = citation.pageNumber ? `, page ${citation.pageNumber}` : ''
              return (
                <button className="cite" onClick={() => onCite(citation)}
                  title={`${citation.documentName}${place}`}
                  aria-label={`Source ${citation.index}: ${citation.documentName}${place}`}>
                  {citation.index}
                </button>
              )
            }
            return <a href={href} target="_blank" rel="noreferrer">{children}</a>
          },
          table: ({ children }) => <div className="table-scroll"><table>{children}</table></div>,
        }}
      >
        {linkCitations(content, citations)}
      </Markdown>
    </div>
  )
})
