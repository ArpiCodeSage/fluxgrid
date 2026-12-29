import { api } from '../api'
import { usePolling } from '../hooks'
import { clock, label, timeAgo } from '../util'

export default function JobDetail({ jobId, onSelect, refreshKey }) {
  const job = usePolling(() => (jobId ? api.job(jobId) : Promise.resolve(null)), [jobId, refreshKey])
  const failures = usePolling(() => (jobId ? api.failuresOf(jobId) : Promise.resolve([])), [jobId, refreshKey])
  const deps = usePolling(() => (jobId ? api.dependenciesOf(jobId) : Promise.resolve([])), [jobId, refreshKey])

  if (!jobId) {
    return (
      <aside className="panel detail">
        <h2>Job detail</h2>
        <p className="muted">Click a job in the table, or create one, to see what happened to it.</p>
      </aside>
    )
  }

  const j = job.data && job.data.id === jobId ? job.data : null

  return (
    <aside className="panel detail">
      <h2>{j ? j.name : 'Loading...'}</h2>
      {job.error && <div className="error">{job.error}</div>}

      {j && (
        <>
          <div>
            <span className={'badge ' + j.status}>{label(j.status)}</span>
          </div>
          <dl className="facts">
            <dt>Id</dt><dd className="mono">{j.id}</dd>
            <dt>Type</dt><dd>{label(j.type)}</dd>
            <dt>Payload</dt><dd className="mono">{j.payload ?? '-'}</dd>
            <dt>Priority</dt><dd>{j.priority}</dd>
            <dt>Attempts</dt><dd>{j.attempts} of {j.maxRetries + 1}</dd>
            <dt>Worker</dt><dd className="mono">{j.workerId ?? '-'}</dd>
            <dt>Lease until</dt><dd>{clock(j.leaseExpiresAt)}</dd>
            <dt>Next run</dt><dd>{clock(j.nextRunAt)}</dd>
            <dt>Created</dt><dd>{timeAgo(j.createdAt)}</dd>
          </dl>
          {j.lastError && <pre className="error-text">{j.lastError}</pre>}
        </>
      )}

      {deps.data && deps.data.length > 0 && (
        <>
          <h3>Waits for</h3>
          <ul className="plain">
            {deps.data.map((d) => (
              <li key={d.parentId}>
                <button className="link mono" onClick={() => onSelect(d.parentId)}>
                  {d.parentId.slice(0, 8)}...
                </button>
              </li>
            ))}
          </ul>
        </>
      )}

      <h3>Triage timeline</h3>
      <p className="muted small">
        LLM = the AI classified it. FALLBACK = the AI was slow or wrong, so the rules did.
      </p>
      {failures.data && failures.data.length === 0 && <p className="muted">No failures for this job.</p>}
      <ol className="timeline">
        {(failures.data || []).map((f) => (
          <li key={f.id}>
            <div>
              <strong>Attempt {f.attempt}</strong>{' '}
              <span className="muted small">{timeAgo(f.createdAt)}</span>
            </div>
            <div>
              <span className={'badge ' + f.category}>{label(f.category)}</span>{' '}
              <span className={'badge src-' + f.source}>{f.source}</span>{' '}
              <span className="muted">{Math.round(f.confidence * 100)}% sure</span>
            </div>
            <div>
              Decision: <span className={'badge act-' + f.decidedAction}>{label(f.decidedAction)}</span>
            </div>
            <div className="muted small">{f.decisionReason}</div>
            {f.rootCause && <div className="small">Cause: {f.rootCause}</div>}
            <details>
              <summary className="muted small">Error text (secrets removed)</summary>
              <pre className="error-text">{f.errorMessage}</pre>
            </details>
          </li>
        ))}
      </ol>
    </aside>
  )
}