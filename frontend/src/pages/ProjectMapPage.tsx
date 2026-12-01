import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { toApiError } from '../api/apiError'
import Alert from '../components/Alert/Alert'
import Button from '../components/Button/Button'
import ErrorBoundary from '../components/ErrorBoundary/ErrorBoundary'
import FullPageSpinner from '../components/FullPageSpinner/FullPageSpinner'
import CoverageSummaryPanel from '../features/coverage/CoverageSummaryPanel'
import { useCoverage } from '../features/coverage/useCoverage'
import ProjectMap, { type TowerSelection } from '../features/map/ProjectMap'
import { useProjectMapData } from '../features/map/useProjectMapData'
import { pluralize } from '../features/projects/format'
import { duplicateProject } from '../features/projects/projectsApi'
import { requestSuggestion } from '../features/suggest/suggestApi'
import type { Suggestion } from '../features/suggest/types'
import TowerListPanel from '../features/towers/TowerListPanel'
import { createTower, deleteTower, updateTower } from '../features/towers/towersApi'
import type { Tower, TowerRequest } from '../features/towers/types'
import type { NoBuildZone, NoBuildZoneRequest } from '../features/zones/types'
import { createZone, deleteZone, updateZone } from '../features/zones/zonesApi'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import './ProjectMapPage.css'

/** Wait this long after the last tower change before recalculating, so quick edits cause one calculation. */
export const COVERAGE_RECALC_DELAY_MS = 500

export default function ProjectMapPage() {
  const params = useParams()
  const projectId = Number(params.id)
  const { state, reload, setTowers, setZones } = useProjectMapData(projectId)
  const [drawingZone, setDrawingZone] = useState(false)
  const [selection, setSelection] = useState<TowerSelection | null>(null)
  // Counts saved tower changes. Coverage reloads when it has stopped changing for a moment (debounced);
  // it only changes after the server confirmed the change, so coverage is never computed from unsaved data.
  const [towersRevision, setTowersRevision] = useState(0)
  const coverageRevision = useDebouncedValue(towersRevision, COVERAGE_RECALC_DELAY_MS)
  const coverage = useCoverage(projectId, coverageRevision)
  // Show "recalculating" right away, also while the debounce is still waiting
  const recalculating = coverage.loading || coverageRevision !== towersRevision
  const [suggestion, setSuggestion] = useState<Suggestion | null>(null)
  const [suggesting, setSuggesting] = useState(false)
  const [suggestNotice, setSuggestNotice] = useState<string | null>(null)
  const towersChanged = () => {
    setTowersRevision((revision) => revision + 1)
    // A proposal was computed for the old plan; after any change it would be misleading
    setSuggestion(null)
  }

  const navigate = useNavigate()
  const [duplicating, setDuplicating] = useState(false)

  // Copy this plan with all towers and open the comparison of the original and the copy
  async function handleDuplicate() {
    setDuplicating(true)
    setSuggestNotice(null)
    try {
      const copy = await duplicateProject(projectId)
      navigate(`/compare?a=${projectId}&b=${copy.id}`)
    } catch (error) {
      setSuggestNotice(toApiError(error).message)
      setDuplicating(false)
    }
  }

  async function handleSuggest() {
    setSuggesting(true)
    setSuggestNotice(null)
    try {
      const result = await requestSuggestion(projectId)
      if (result.found) {
        setSuggestion(result)
      } else {
        setSuggestion(null)
        setSuggestNotice(result.message)
      }
    } catch (error) {
      setSuggestNotice(toApiError(error).message)
    } finally {
      setSuggesting(false)
    }
  }

  // Accept = create the proposed tower like any other; coverage then recalculates as usual
  async function handleAcceptSuggestion() {
    if (suggestion?.tower) {
      await handleCreate(suggestion.tower)
    }
  }

  // Each change is saved first; the list is updated from the server's answer (no full reload)
  async function handleCreate(request: TowerRequest) {
    const created = await createTower(projectId, request)
    setTowers((towers) => [...towers, created])
    towersChanged()
  }

  async function handleMove(tower: Tower, latitude: number, longitude: number) {
    const updated = await updateTower(projectId, tower.id, {
      name: tower.name,
      type: tower.type,
      latitude: Math.round(latitude * 1e6) / 1e6,
      longitude: Math.round(longitude * 1e6) / 1e6,
      // Keep the tower's own values; otherwise the backend would reset them to the type defaults
      frequencyMHz: tower.frequencyMHz,
      transmitPowerDbm: tower.transmitPowerDbm,
      rangeKm: tower.rangeKm,
      cost: tower.cost,
    })
    setTowers((towers) => towers.map((t) => (t.id === updated.id ? updated : t)))
    towersChanged()
  }

  // Zones do not change coverage, only where towers may go, so an open suggestion becomes outdated
  async function handleCreateZone(request: NoBuildZoneRequest) {
    const created = await createZone(projectId, request)
    setZones((zones) => [...zones, created])
    setSuggestion(null)
  }

  async function handleRenameZone(zone: NoBuildZone, name: string) {
    const updated = await updateZone(projectId, zone.id, { ...boundsOf(zone), name })
    setZones((zones) => zones.map((z) => (z.id === updated.id ? updated : z)))
  }

  async function handleDeleteZone(zone: NoBuildZone) {
    await deleteZone(projectId, zone.id)
    setZones((zones) => zones.filter((z) => z.id !== zone.id))
    setSuggestion(null)
  }

  async function handleDelete(tower: Tower) {
    await deleteTower(projectId, tower.id)
    setTowers((towers) => towers.filter((t) => t.id !== tower.id))
    setSelection((current) => (current?.towerId === tower.id ? null : current))
    towersChanged()
  }

  if (!Number.isInteger(projectId) || projectId <= 0) {
    return (
      <ProjectProblem title="Project not found" message="This link does not point to a project." />
    )
  }
  if (state.status === 'loading') {
    return (
      <main className="page page--full">
        <FullPageSpinner label="Loading project…" />
      </main>
    )
  }
  if (state.status === 'error') {
    const { status, message } = state.error
    if (status === 404) {
      return <ProjectProblem title="Project not found" message="It may have been deleted." />
    }
    if (status === 403) {
      return <ProjectProblem title="No access" message="This project belongs to another account." />
    }
    return <ProjectProblem title="Could not load the project" message={message} onRetry={reload} />
  }

  const { project, towers, towerTypes, zones } = state
  return (
    <main className="page page--full project-page">
      <header className="project-page__header">
        <Link to="/projects" className="project-page__back">
          ← Projects
        </Link>
        <h1 className="project-page__title">{project.name}</h1>
        <span className="project-page__help">
          Click inside the dashed area to add a tower · drag a marker to move it
        </span>
        <span className="project-page__meta">
          {pluralize(towers.length, 'tower')}
          {zones.length > 0 && ` · ${pluralize(zones.length, 'no-build zone')}`}
        </span>
        {suggestNotice && (
          <span className="project-page__notice" role="status">
            {suggestNotice}
          </span>
        )}
        <Button
          variant="secondary"
          onClick={() => setDrawingZone((drawing) => !drawing)}
          aria-pressed={drawingZone}
          className="project-page__suggest"
        >
          {drawingZone ? 'Cancel drawing' : 'Draw no-build zone'}
        </Button>
        <Button
          variant="secondary"
          onClick={handleDuplicate}
          loading={duplicating}
          loadingText="Copying…"
          className="project-page__suggest"
        >
          Duplicate as new plan
        </Button>
        <Button
          onClick={handleSuggest}
          loading={suggesting}
          loadingText="Finding the best spot…"
          className="project-page__suggest"
        >
          Suggest tower
        </Button>
      </header>
      <div className="project-page__body">
        <aside className="project-page__sidebar" aria-label="Plan">
          <CoverageSummaryPanel
            project={project}
            coverage={coverage.data}
            loading={recalculating}
            error={coverage.error}
          />
          <TowerListPanel
            towers={towers}
            selectedTowerId={selection?.towerId ?? null}
            onSelect={(tower) => setSelection({ towerId: tower.id, source: 'list' })}
          />
        </aside>
        <div className="project-page__map">
          {/* If the map itself crashes, the rest of the page (summary, tower list) keeps working */}
          <ErrorBoundary fallback={(_, reset) => <MapCrashed onRetry={reset} />}>
            <ProjectMap
              key={project.id}
              project={project}
              towers={towers}
              towerTypes={towerTypes}
              onCreateTower={handleCreate}
              onMoveTower={handleMove}
              onDeleteTower={handleDelete}
              selection={selection}
              onSelectTower={(tower) => setSelection({ towerId: tower.id, source: 'map' })}
              coverage={coverage.data}
              recalculating={recalculating}
              suggestion={suggestion}
              onAcceptSuggestion={handleAcceptSuggestion}
              onDismissSuggestion={() => setSuggestion(null)}
              zones={zones}
              drawingZone={drawingZone}
              onDrawingZoneChange={setDrawingZone}
              onCreateZone={handleCreateZone}
              onRenameZone={handleRenameZone}
              onDeleteZone={handleDeleteZone}
            />
          </ErrorBoundary>
        </div>
      </div>
    </main>
  )
}

function boundsOf(zone: NoBuildZone) {
  return { minLat: zone.minLat, minLng: zone.minLng, maxLat: zone.maxLat, maxLng: zone.maxLng }
}

function MapCrashed({ onRetry }: { onRetry: () => void }) {
  return (
    <section className="map-crashed" role="alert">
      <h2>The map could not be displayed</h2>
      <p>
        Your project and towers are safe. Try again, or reload the page if this keeps happening.
      </p>
      <Button onClick={onRetry}>Try again</Button>
    </section>
  )
}

function ProjectProblem({
  title,
  message,
  onRetry,
}: {
  title: string
  message: string
  onRetry?: () => void
}) {
  return (
    <main className="page page--scroll">
      <section className="project-problem">
        <h1>{title}</h1>
        <Alert variant={onRetry ? 'error' : 'info'}>{message}</Alert>
        <div className="project-problem__actions">
          {onRetry && <Button onClick={onRetry}>Try again</Button>}
          <Link to="/projects">Back to projects</Link>
        </div>
      </section>
    </main>
  )
}
