import { useEffect, useState } from 'react'

/**
 * Returns `value`, but only after it has stopped changing for `delayMs`.
 * Many quick changes (e.g. dragging several towers) therefore cause one update instead of one per change.
 * The first value is returned immediately.
 */
export function useDebouncedValue<T>(value: T, delayMs: number): T {
  const [debounced, setDebounced] = useState(value)

  useEffect(() => {
    const timer = window.setTimeout(() => setDebounced(value), delayMs)
    // A new value before the delay is over cancels the pending update
    return () => window.clearTimeout(timer)
  }, [value, delayMs])

  return debounced
}
