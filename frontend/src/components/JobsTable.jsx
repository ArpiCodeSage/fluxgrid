import { useState } from 'react'
import { api } from '../api'
import { usePolling } from '../hooks'
import { label, timeAgo } from '../util'

const PAGE_SIZE = 10

export default function JobsTable({ filter, onFilter, selectedId, onSelect, refreshKey, onChanged }) {
  const [page, setPage] = useState(0)
  const [actionError, setActionError] = useState(null)
  const { data, error } = usePolling(() => api.jobs(filter, page, PAGE_SIZE), [filter, page, refreshKey])

  async function act(event, action, id) {
    event.stopPropagation()
    setActionError(null)
    try {
      await action(id)
      onChanged()
    } catch (e) {
      setActionError(e.message)
    }
  }

  const jobs = data ? data.content : []

  return (
    <section className="panel">
      <div className="panel-head">
        <h2>
          Jobs{' '}
          {filter && (
            <span className="muted">
              (only {label(filter)}){' '}
              <button className="link" onClick={() => onFilter('')}>show all</button>
            </span>
          )}
        </h2>
        <span className="muted">{data ? data.totalElements + ' jobs' : ''}</span>
      </div>
      {error && <div className="error">{error}</div>}
      {actionError && <div className="error">{actionError}</div>}
      <table>
        <thead>
          <tr>
            <th>Name</th>
            <th>Status</th>
            <th>Prio</th>
            <th>Attempts</th>
            <th>Worker</th>
            <th>Updated</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          {jobs.map((job) => (
            <tr
              key={job.id}
              className={job.id === selectedId ? 'selected' : ''}
              onClick={() => onSelect(job.id)}
            >
              <td>{job.name}</td>
              <td><span className={'badge ' + job.status}>{label(job.status)}</span></td>
              <td>{job.priority}</td>
              <td>{job.attempts} / {job.maxRetries + 1}</td>
              <td className="mono">{job.workerId ?? '-'}</td>
              <td>{timeAgo(job.updatedAt)}</td>
              <td className="actions">
                {job.status === 'PENDING' && (
                  <button onClick={(e) => act(e, api.cancel, job.id)}>Cancel</button>
                )}
                {job.status === 'DEAD_LETTER' && (
                  <button onClick={(e) => act(e, api.replay, job.id)}>Replay</button>
                )}
                {(job.status === 'PAUSED' || job.status === 'ESCALATED') && (
                  <button onClick={(e) => act(e, api.resume, job.id)}>Resume</button>
                )}
              </td>
            </tr>
          ))}
          {data && jobs.length === 0 && (
            <tr>
              <td colSpan="7" className="muted">No jobs here yet.</td>
            </tr>
          )}
        </tbody>
      </table>
      <div className="pager">
        <button disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
        <span className="muted">Page {page + 1} of {Math.max(1, data ? data.totalPages : 1)}</span>
        <button disabled={!data || page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Next</button>
      </div>
    </section>
  )
}