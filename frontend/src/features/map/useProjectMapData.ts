import { useCallback, useEffect, useState } from 'react'
import { toApiError, type ApiError } from '../../api/apiError'
import { fetchProject } from '../projects/projectsApi'
import type { Project } from '../projects/types'
import { fetchTowerTypes, fetchTowers } from '../towers/towersApi'
import type { Tower, TowerTypeInfo } from '../towers/types'
import type { NoBuildZone } from '../zones/types'
import { fetchZones } from '../zones/zonesApi'

type State =
  | { status: 'loading' }
  | { status: 'error'; error: ApiError }
  | {
      status: 'ready'
      project: Project
      towers: Tower[]
      towerTypes: TowerTypeInfo[]
      zones: NoBuildZone[]
    }

/**
 * Loads a project, its towers, its no-build zones and the tower types in parallel. `setTowers` and `setZones` let
 * the page update a list after a change without reloading everything.
 */
export function useProjectMapData(projectId: number) {
  const [state, setState] = useState<State>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let cancelled = false
    Promise.all([
      fetchProject(projectId),
      fetchTowers(projectId),
      fetchTowerTypes(),
      fetchZones(projectId),
    ])
      .then(([project, towers, towerTypes, zones]) => {
        if (!cancelled) setState({ status: 'ready', project, towers, towerTypes, zones })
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

  const setZones = useCallback((update: (zones: NoBuildZone[]) => NoBuildZone[]) => {
    setState((current) =>
      current.status === 'ready' ? { ...current, zones: update(current.zones) } : current,
    )
  }, [])

  return { state, reload, setTowers, setZones }
}
