import { useCallback, useEffect, useState } from 'react'
import { toApiError } from '../../api/apiError'
import { fetchProjects } from './projectsApi'
import type { Page, Project } from './types'

type State =
  | { status: 'loading'; data: Page<Project> | null; error: null }
  | { status: 'success'; data: Page<Project>; error: null }
  | { status: 'error'; data: Page<Project> | null; error: string }

/**
 * Loads one page of the user's projects. `reload()` fetches the same page again (e.g. after a change).
 * While reloading, the previous data stays visible so the list does not flicker.
 */
export function useProjects(page: number) {
  const [state, setState] = useState<State>({ status: 'loading', data: null, error: null })
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let cancelled = false
    fetchProjects(page)
      .then((data) => {
        if (!cancelled) setState({ status: 'success', data, error: null })
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setState((previous) => ({
            status: 'error',
            data: previous.data,
            error: toApiError(error).message,
          }))
        }
      })
    return () => {
      cancelled = true
    }
  }, [page, reloadKey])

  const reload = useCallback(() => {
    setState((previous) => ({ status: 'loading', data: previous.data, error: null }))
    setReloadKey((key) => key + 1)
  }, [])

  return { ...state, reload }
}
