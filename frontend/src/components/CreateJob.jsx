import { useState } from 'react'
import { api } from '../api'

const DEMOS = [
  { label: 'Works', payload: '{}', hint: 'Finishes after about 3 seconds' },
  { label: 'Timeout', payload: 'timeout', hint: 'Transient: retried with backoff, then dead letter' },
  { label: 'Flaky', payload: 'flaky', hint: 'Fails twice, works on the third try' },
  { label: 'Out of memory', payload: 'oom', hint: 'Resource problem: paused or escalated' },
  { label: 'Bad credentials', payload: 'auth', hint: 'Permanent: dead letter. The key in the error is hidden.' },
  { label: 'Bad input', payload: 'bad', hint: 'Permanent: dead letter' },
  { label: 'Code bug', payload: 'bug', hint: 'Escalated to a human' },
  { label: 'Slow (20 s)', payload: 'slow', hint: 'A long job. Heartbeats keep its lease alive.' },
]

export default function CreateJob({ onChanged, onSelect }) {
  const [name, setName] = useState('')
  const [type, setType] = useState('EMAIL')
  const [priority, setPriority] = useState(5)
  const [payload, setPayload] = useState('{}')
  const [message, setMessage] = useState(null)
  const [busy, setBusy] = useState(false)//tracks whether a job creation request is currently in progress : to disable buttons while the request is running 

  async function create(body) {
    setBusy(true)
    setMessage(null)
    try {
      const job = await api.createJob(body)
      setMessage({ kind: 'ok', text: 'Created ' + job.name })
      onChanged()
      onSelect(job.id) //both custom functions
    } catch (e) {
      setMessage({ kind: 'error', text: e.message })
    } finally {
      setBusy(false)
    }
  }

  function submit(event) {
    event.preventDefault()
    create({ name, type, payload, priority: Number(priority) })
  }

  function demo(d) {
    const slug = d.label.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '')
    create({
      name: 'demo-' + slug + '-' + Date.now().toString().slice(-5),
      type: 'EMAIL',
      payload: d.payload,
    })
  }

  return (
    <section className="panel">
      <h2>Create a job</h2>
      <form className="form" onSubmit={submit}>
        <input placeholder="name" value={name} onChange={(e) => setName(e.target.value)} required />
        <select value={type} onChange={(e) => setType(e.target.value)}>
          <option>EMAIL</option>
          <option>REPORT</option>
          <option>DATA_PROCESSING</option>
        </select>
        <input
          type="number"
          min="0"
          max="10"
          value={priority}
          onChange={(e) => setPriority(e.target.value)}
          title="Priority from 0 to 10. Higher runs first."
        />
        <input placeholder="payload" value={payload} onChange={(e) => setPayload(e.target.value)} />
        <button className="primary" disabled={busy}>Create</button>
      </form>
      <div className="demos">
        <span className="muted">Quick demo:</span>
        {DEMOS.map((d) => (
          <button key={d.label} className="chip" title={d.hint} disabled={busy} onClick={() => demo(d)}>
            {d.label}
          </button>
        ))}
      </div>
      {message && <div className={message.kind === 'ok' ? 'notice' : 'error'}>{message.text}</div>}
    </section>
  )
}