import { api } from '../api'
import { usePolling } from '../hooks'
import { label, timeAgo } from '../util'

export default function RecentDecisions({ onSelect, refreshKey }) {
  const { data } = usePolling(() => api.recentFailures(8), [refreshKey])

  return (
    <section className="panel">
      <h2>Recent triage decisions</h2>
      {data && data.length === 0 && (
        <p className="muted">No failures yet. Try one of the quick demo buttons above.</p>
      )}
      <ul className="feed">
        {(data || []).map((f) => (
          <li key={f.jobId + '-' + f.attempt + '-' + f.createdAt} onClick={() => onSelect(f.jobId)}>
            <div>
              <strong>{f.jobName}</strong>{' '}
              <span className="muted small">attempt {f.attempt} · {timeAgo(f.createdAt)}</span>
            </div>
            <div>
              <span className={'badge ' + f.category}>{label(f.category)}</span>{' '}
              <span className={'badge src-' + f.source}>{f.source}</span>{' '}
              <span className="muted">{Math.round(f.confidence * 100)}%</span>{' → '}
              <span className={'badge act-' + f.decidedAction}>{label(f.decidedAction)}</span>
            </div>
            <div className="muted small">{f.decisionReason}</div>
          </li>
        ))}
      </ul>
    </section>
  )
}