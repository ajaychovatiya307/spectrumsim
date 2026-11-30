import axios from 'axios'
import { useEffect, useState } from 'react'
import { toApiError } from '../../api/apiError'
import { fetchCoverage } from './coverageApi'
import type { Coverage } from './types'

export interface CoverageState {
  /** Latest successful result. Stays available while a newer one loads, so the map does not flash empty. */
  data: Coverage | null
  loading: boolean
  /** Message of the last failed load, or null. */
  error: string | null
}

/**
 * Loads the coverage of a project.
 * Change `revision` (e.g. after a tower was added) to load it again; an older request still in flight is
 * cancelled, so a slow, outdated answer can never overwrite a newer one.
 * Pass `null` when no project is selected yet: nothing is loaded (hooks cannot be called conditionally).
 */
export function useCoverage(projectId: number | null, revision = 0): CoverageState {
  const [state, setState] = useState<CoverageState>({ data: null, loading: true, error: null })
  // Which request the current state belongs to; a change means "loading" without an extra state update
  const [loadedKey, setLoadedKey] = useState<string | null>(null)
  const requestKey = `${projectId}:${revision}`

  useEffect(() => {
    if (projectId === null) return
    const controller = new AbortController()
    fetchCoverage(projectId, controller.signal)
      .then((data) => {
        // A response can still arrive after cancelling (e.g. it was already on its way): ignore it
        if (controller.signal.aborted) return
        setState({ data, loading: false, error: null })
        setLoadedKey(requestKey)
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted || axios.isCancel(error)) return
        setState((previous) => ({ ...previous, loading: false, error: toApiError(error).message }))
        setLoadedKey(requestKey)
      })
    return () => controller.abort()
  }, [projectId, requestKey])

  if (projectId === null) {
    return { data: null, loading: false, error: null }
  }
  // A new request is pending until its own answer arrives
  return loadedKey === requestKey ? state : { ...state, loading: true }
}
