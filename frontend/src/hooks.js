import { useEffect, useState } from 'react'

/** Calls loader() now and then every intervalMs. Calls it again whenever something in deps changes. */
export function usePolling(loader, deps, intervalMs = 3000) {
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    let stopped = false

    async function run() {
      try {
        const result = await loader()
        if (!stopped) {
          setData(result)
          setError(null)
        }
      } catch (e) {
        if (!stopped) setError(e.message)
      }
    }

    run()
    const timer = setInterval(run, intervalMs)
    return () => {
      stopped = true
      clearInterval(timer)//prevents future scheduled calls to run()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps)

  return { data, error }
}