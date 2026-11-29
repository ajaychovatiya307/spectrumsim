import { useCallback, useEffect, useState } from 'react'
import { toApiError, type ApiError } from '../../api/apiError'
import { fetchProject } from '../projects/projectsApi'
import type { Project } from '../projects/types'
import { fetchTowers } from '../towers/towersApi'
import type { Tower } from '../towers/types'

type State =
  | { status: 'loading' }
  | { status: 'error'; error: ApiError }
  | { status: 'ready'; project: Project; towers: Tower[] }

/**
 * Loads a project and its towers in parallel. `setTowers` lets the page update the list after a
 * change without reloading everything.
 */
export function useProjectMapData(projectId: number) {
  const [state, setState] = useState<State>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let cancelled = false
    Promise.all([fetchProject(projectId), fetchTowers(projectId)])
      .then(([project, towers]) => {
        if (!cancelled) setState({ status: 'ready', project, towers })
      })
      .catch((error: unknown) => {
        if (!cancelled) setState({ status: 'error', error: toApiError(error) })
      })
    return () => {
      cancelled = true
    }
  }, [projectId, reloadKey])

  const reload = useCallback(() => {
    setState({ status: 'loading' })
    setReloadKey((key) => key + 1)
  }, [])

  const setTowers = useCallback((update: (towers: Tower[]) => Tower[]) => {
    setState((current) =>
      current.status === 'ready' ? { ...current, towers: update(current.towers) } : current,
    )
  }, [])

  return { state, reload, setTowers }
}
