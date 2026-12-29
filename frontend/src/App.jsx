import { useState } from 'react'
import StatusCards from './components/StatusCards'
import CreateJob from './components/CreateJob'
import JobsTable from './components/JobsTable'
import JobDetail from './components/JobDetail'
import RecentDecisions from './components/RecentDecisions'

export default function App() {
  const [filter, setFilter] = useState('')
  const [selectedId, setSelectedId] = useState(null)
  const [refreshKey, setRefreshKey] = useState(0)
  const refresh = () => setRefreshKey((k) => k + 1)

  return (
    <div className="page">
      <header className="topbar">
        <div>
          <div className="brand">Flux<span>Grid</span></div>
          <div className="tagline">Distributed job orchestration · AI failure triage</div>
        </div>
        <div className="live"><span className="dot"></span> Live · refreshes every 3 s</div>
      </header>

      <div className="layout">
        <main className="main">
          <StatusCards filter={filter} onFilter={setFilter} refreshKey={refreshKey} />
          <CreateJob onChanged={refresh} onSelect={setSelectedId} />
          <JobsTable
            key={filter}
            filter={filter}
            onFilter={setFilter}
            selectedId={selectedId}
            onSelect={setSelectedId}
            refreshKey={refreshKey}
            onChanged={refresh}
          />
          <RecentDecisions onSelect={setSelectedId} refreshKey={refreshKey} />
        </main>
        <JobDetail jobId={selectedId} onSelect={setSelectedId} refreshKey={refreshKey} />
      </div>
    </div>
  )
}