async function request(path, options) {
  const response = await fetch(path, options)
  if (!response.ok) {
    let message = 'HTTP ' + response.status
    try {
      const problem = await response.json()
      if (problem.detail) message = problem.detail
      if (problem.errors) message += ' ' + JSON.stringify(problem.errors)
    } catch {
      // the answer had no JSON body
    }
    throw new Error(message)
  }
  return response.json()
}

const post = (path) => request(path, { method: 'POST' })

export const api = {
  stats: () => request('/api/stats'),
  jobs: (status, page, size) =>
    request('/api/jobs?page=' + page + '&size=' + size + (status ? '&status=' + status : '')),
  job: (id) => request('/api/jobs/' + id),
  failuresOf: (id) => request('/api/jobs/' + id + '/failures'),
  dependenciesOf: (id) => request('/api/jobs/' + id + '/dependencies'),
  recentFailures: (size) => request('/api/failures?size=' + size),
  createJob: (body) =>
    request('/api/jobs', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),//converted into JSON string
    }),
  cancel: (id) => post('/api/jobs/' + id + '/cancel'),
  replay: (id) => post('/api/jobs/' + id + '/replay'),
  resume: (id) => post('/api/jobs/' + id + '/resume'),
}