import { useEffect, useState } from 'react'
import { fetchHealth } from './healthApi'

export type ApiStatus = 'checking' | 'up' | 'down'

/** How often the API is re-checked while the page is open. */
const CHECK_INTERVAL_MS = 30_000

/**
 * Polls GET /api/v1/health and reports whether the backend is reachable.
 * Starts as "checking", then becomes "up" or "down" after each check.
 */
export function useApiStatus(): { status: ApiStatus; lastChecked: Date | null } {
  const [status, setStatus] = useState<ApiStatus>('checking')
  const [lastChecked, setLastChecked] = useState<Date | null>(null)

  useEffect(() => {
    // Cancels an in-flight request when the component unmounts
    const controller = new AbortController()

    const check = async () => {
      try {
        const health = await fetchHealth(controller.signal)
        setStatus(health.status === 'UP' ? 'up' : 'down')
      } catch {
        if (controller.signal.aborted) {
          return // unmounted: do not update state
        }
        setStatus('down')
      }
      setLastChecked(new Date())
    }

    void check()
    const intervalId = window.setInterval(() => void check(), CHECK_INTERVAL_MS)

    return () => {
      controller.abort()
      window.clearInterval(intervalId)
    }
  }, [])

  return { status, lastChecked }
}
