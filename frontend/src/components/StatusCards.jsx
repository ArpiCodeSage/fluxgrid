import { api } from '../api'
import { usePolling } from '../hooks'
import { label } from '../util'

const STATUSES = ['PENDING', 'RUNNING', 'COMPLETED', 'DEAD_LETTER', 'PAUSED', 'ESCALATED', 'CANCELLED']

export default function StatusCards({ filter, onFilter, refreshKey }) { //extracts three properties from the component's props object(JavaScript object destructuring)
  const { data: stats, error } = usePolling(() => api.stats(), [refreshKey]) //very important line

  return (
    <section>
      {error && <div className="error">Cannot reach the API. Is Spring running on port 8080? ({error})</div>}
      <div className="cards">
        {STATUSES.map((status) => (
          <button
            key={status}
            className={'card ' + status + (filter === status ? ' active' : '')}
            onClick={() => onFilter(filter === status ? '' : status)}
            title="Click to filter the table"
          >
            <div className="count">{stats ? (stats.jobsByStatus[status] ?? 0) : '-'}</div>
            <div className="label">{label(status)}</div>
          </button>
        ))}
      </div>
    </section>
  )
}