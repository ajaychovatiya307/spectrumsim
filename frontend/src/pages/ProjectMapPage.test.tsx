import { cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError, type AxiosResponse } from 'axios'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as coverageApi from '../features/coverage/coverageApi'
import type { Coverage } from '../features/coverage/types'
import * as projectsApi from '../features/projects/projectsApi'
import * as suggestApi from '../features/suggest/suggestApi'
import type { Suggestion } from '../features/suggest/types'
import type { Project } from '../features/projects/types'
import * as towersApi from '../features/towers/towersApi'
import type { Tower } from '../features/towers/types'
import type { NoBuildZone } from '../features/zones/types'
import * as zonesApi from '../features/zones/zonesApi'
import ProjectMapPage, { COVERAGE_RECALC_DELAY_MS } from './ProjectMapPage'

vi.mock('../features/coverage/coverageApi')
vi.mock('../features/projects/projectsApi')
vi.mock('../features/suggest/suggestApi')
vi.mock('../features/towers/towersApi')
vi.mock('../features/zones/zonesApi')
// Leaflet needs a real browser layout; the map itself is checked in the browser, not in jsdom
let mapShouldCrash = false

vi.mock('../features/map/ProjectMap', () => ({
  default: ({
    project,
    towers,
    selection,
    recalculating,
    onMoveTower,
    suggestion,
    onAcceptSuggestion,
    onDismissSuggestion,
    zones = [],
    drawingZone,
    onDrawingZoneChange,
    onCreateZone,
    onRenameZone,
    onDeleteZone,
  }: {
    project: Project
    towers: Tower[]
    selection: { towerId: number; source: string } | null
    recalculating?: boolean
    onMoveTower: (tower: Tower, lat: number, lng: number) => Promise<void>
    suggestion?: { tower: { name: string } | null } | null
    onAcceptSuggestion?: () => Promise<void>
    onDismissSuggestion?: () => void
    zones?: NoBuildZone[]
    drawingZone?: boolean
    onDrawingZoneChange?: (drawing: boolean) => void
    onCreateZone?: (
      request: Omit<NoBuildZone, 'id' | 'projectId' | 'createdAt' | 'updatedAt'>,
    ) => Promise<void>
    onRenameZone?: (zone: NoBuildZone, name: string) => Promise<void>
    onDeleteZone?: (zone: NoBuildZone) => Promise<void>
  }) => {
    if (mapShouldCrash) {
      throw new Error('Leaflet exploded')
    }
    return (
      <div data-testid="map">
        map of {project.name} with {towers.length} towers
        <span data-testid="map-selection">
          {selection ? `${selection.towerId} from ${selection.source}` : 'none'}
        </span>
        {recalculating && <span>recalculating</span>}
        <button onClick={() => void onMoveTower(towers[0], 8.51, 76.91)}>move first tower</button>
        <span data-testid="map-zones">{zones.map((z) => z.name).join(', ') || 'no zones'}</span>
        {drawingZone && (
          <button
            onClick={() => {
              onDrawingZoneChange?.(false)
              void onCreateZone?.({ name: 'Sea', ...SEA_BOUNDS })
            }}
          >
            draw sea zone
          </button>
        )}
        {zones[0] && (
          <>
            <button onClick={() => void onRenameZone?.(zones[0], 'Arabian Sea')}>
              rename zone
            </button>
            <button onClick={() => void onDeleteZone?.(zones[0])}>delete zone</button>
          </>
        )}
        {suggestion?.tower && (
          <div>
            preview of {suggestion.tower.name}
            <button onClick={() => void onAcceptSuggestion?.()}>accept suggestion</button>
            <button onClick={() => onDismissSuggestion?.()}>dismiss suggestion</button>
          </div>
        )}
      </div>
    )
  },
}))

const SEA_BOUNDS = { minLat: 8.42, minLng: 76.84, maxLat: 8.62, maxLng: 76.9 }

const coverageMock = vi.mocked(coverageApi)
const zonesMock = vi.mocked(zonesApi)
const projects = vi.mocked(projectsApi)
const suggestMock = vi.mocked(suggestApi)
const towers = vi.mocked(towersApi)

const PROJECT: Project = {
  id: 7,
  name: 'Trivandrum 5G',
  description: null,
  minLat: 8.42,
  minLng: 76.84,
  maxLat: 8.62,
  maxLng: 77.04,
  towerCount: 2,
  createdAt: '2026-11-01T10:00:00Z',
  updatedAt: '2026-11-20T10:00:00Z',
}

const COVERAGE: Coverage = {
  projectId: 7,
  summary: {
    towerCount: 2,
    towersByType: { FIVE_G_MMWAVE: 0, FIVE_G_MIDBAND: 0, FOUR_G_LTE: 2 },
    totalCost: 5000000,
    totalCells: 100,
    strongCells: 40,
    weakCells: 21,
    deadZoneCells: 39,
    coveragePercent: 61,
    strongCoveragePercent: 40,
    rows: 10,
    columns: 10,
    cellSizeMeters: 200,
    calculationTimeMs: 1,
    calculatedAt: '2026-12-01T10:00:00Z',
    strongThresholdDbm: -85,
    weakThresholdDbm: -100,
  },
  cells: [],
}

function tower(id: number): Tower {
  return {
    id,
    projectId: 7,
    name: `Tower ${id}`,
    latitude: 8.5,
    longitude: 76.9,
    type: 'FOUR_G_LTE',
    frequencyMHz: 1800,
    transmitPowerDbm: 46,
    rangeKm: 5,
    cost: 2500000,
    createdAt: '2026-11-01T10:00:00Z',
    updatedAt: '2026-11-01T10:00:00Z',
  }
}

function httpError(status: number) {
  return new AxiosError('x', 'ERR_BAD_REQUEST', undefined, null, {
    status,
    data: { status, message: 'x' },
    headers: {},
  } as AxiosResponse)
}

function renderAt(path: string) {
  router = createMemoryRouter(
    [
      { path: '/projects/:id', element: <ProjectMapPage /> },
      { path: '/projects', element: <p>Projects list</p> },
      { path: '/compare', element: <p>Compare page</p> },
    ],
    { initialEntries: [path] },
  )
  return render(<RouterProvider router={router} />)
}

let router: ReturnType<typeof createMemoryRouter>

describe('ProjectMapPage', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    mapShouldCrash = false
    coverageMock.fetchCoverage.mockResolvedValue(COVERAGE)
    zonesMock.fetchZones.mockResolvedValue([])
  })
  afterEach(cleanup)

  it('loads the project and its towers and shows them on the map', async () => {
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1), tower(2)])
    towers.fetchTowerTypes.mockResolvedValue([])

    renderAt('/projects/7')

    expect(screen.getByText('Loading project…')).toBeTruthy()
    expect(await screen.findByRole('heading', { name: 'Trivandrum 5G' })).toBeTruthy()
    expect(screen.getByText('2 towers')).toBeTruthy()
    expect(screen.getByTestId('map').textContent).toContain('map of Trivandrum 5G with 2 towers')
    expect(projects.fetchProject).toHaveBeenCalledWith(7)
    expect(towers.fetchTowers).toHaveBeenCalledWith(7)
  })

  it('shows the plan summary from the coverage API next to the map', async () => {
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1), tower(2)])
    towers.fetchTowerTypes.mockResolvedValue([])

    renderAt('/projects/7')

    const summary = await screen.findByRole('region', { name: 'Coverage summary' })
    expect(await within(summary).findByText('61.0%')).toBeTruthy()
    expect(within(summary).getByText('₹50,00,000')).toBeTruthy()
    expect(within(summary).getByText(/39 cells/)).toBeTruthy()
    expect(coverageMock.fetchCoverage).toHaveBeenCalledWith(7, expect.any(AbortSignal))
  })

  it('shows the tower list next to the map; choosing a tower focuses it on the map', async () => {
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1), tower(2)])
    towers.fetchTowerTypes.mockResolvedValue([])

    renderAt('/projects/7')

    const row = await screen.findByRole('button', { name: /Tower 2/ })
    expect(screen.getByTestId('map-selection').textContent).toBe('none')
    await userEvent.click(row)
    expect(screen.getByTestId('map-selection').textContent).toBe('2 from list')
    expect(row.getAttribute('aria-current')).toBe('true')
  })

  it('recalculates coverage once, shortly after several quick tower changes', async () => {
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1), tower(2)])
    towers.fetchTowerTypes.mockResolvedValue([])
    towers.updateTower.mockImplementation(async (_projectId, towerId, data) => ({
      ...tower(towerId),
      ...data,
    }))

    renderAt('/projects/7')
    const move = await screen.findByRole('button', { name: 'move first tower' })
    await waitFor(() => expect(coverageMock.fetchCoverage).toHaveBeenCalledTimes(1))

    // Three moves in quick succession
    await userEvent.click(move)
    await userEvent.click(move)
    await userEvent.click(move)

    // The map shows "recalculating" right away, before the debounce has fired
    expect(screen.getByText('recalculating')).toBeTruthy()
    expect(towers.updateTower).toHaveBeenCalledTimes(3)
    // ...but coverage is requested only once more, after the changes stopped
    await waitFor(() => expect(coverageMock.fetchCoverage).toHaveBeenCalledTimes(2), {
      timeout: COVERAGE_RECALC_DELAY_MS + 1000,
    })
    await waitFor(() => expect(screen.queryByText('recalculating')).toBeNull())
    await new Promise((r) => setTimeout(r, COVERAGE_RECALC_DELAY_MS + 100))
    expect(coverageMock.fetchCoverage).toHaveBeenCalledTimes(2)
  })

  it('suggests a tower, and accepting it creates the tower and recalculates coverage', async () => {
    const suggestion: Suggestion = {
      found: true,
      message: 'Covers 1959 cells that had no coverage before.',
      tower: {
        name: 'Suggested 4G LTE 3',
        latitude: 8.5,
        longitude: 76.94,
        type: 'FOUR_G_LTE',
        frequencyMHz: 1800,
        transmitPowerDbm: 46,
        rangeKm: 5,
        cost: 2500000,
      },
      coverageBeforePercent: 61,
      coverageAfterPercent: 80,
      coverageGainPercent: 19,
      addedCost: 2500000,
      deadZone: { cellCount: 30, areaKm2: 1.2, centerLatitude: 8.5, centerLongitude: 76.94 },
      candidatesEvaluated: 105,
      calculationTimeMs: 11,
    }
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1), tower(2)])
    towers.fetchTowerTypes.mockResolvedValue([])
    suggestMock.requestSuggestion.mockResolvedValue(suggestion)
    towers.createTower.mockResolvedValue({ ...tower(3), name: 'Suggested 4G LTE 3' })
    coverageMock.fetchCoverage
      .mockResolvedValueOnce(COVERAGE)
      .mockResolvedValueOnce({ ...COVERAGE, summary: { ...COVERAGE.summary, coveragePercent: 80 } })

    renderAt('/projects/7')
    await userEvent.click(await screen.findByRole('button', { name: 'Suggest tower' }))

    expect(await screen.findByText('preview of Suggested 4G LTE 3')).toBeTruthy()
    expect(suggestMock.requestSuggestion).toHaveBeenCalledWith(7)
    expect(towers.createTower).not.toHaveBeenCalled() // only a preview so far

    await userEvent.click(screen.getByRole('button', { name: 'accept suggestion' }))

    expect(towers.createTower).toHaveBeenCalledWith(7, suggestion.tower)
    await waitFor(() => expect(screen.queryByText(/preview of/)).toBeNull())
    expect(screen.getByText('3 towers')).toBeTruthy()
    // Coverage is recalculated and the higher percentage is shown
    const summary = screen.getByRole('region', { name: 'Coverage summary' })
    expect(
      await within(summary).findByText('80.0%', {}, { timeout: COVERAGE_RECALC_DELAY_MS + 1000 }),
    ).toBeTruthy()
  })

  it('dismissing a suggestion removes the preview without creating anything', async () => {
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1)])
    towers.fetchTowerTypes.mockResolvedValue([])
    suggestMock.requestSuggestion.mockResolvedValue({
      found: true,
      message: 'x',
      tower: {
        name: 'Suggested 5G mmWave 2',
        latitude: 8.5,
        longitude: 76.94,
        type: 'FIVE_G_MMWAVE',
      },
      coverageBeforePercent: 61,
      coverageAfterPercent: 62,
      coverageGainPercent: 1,
      addedCost: 1500000,
      deadZone: null,
      candidatesEvaluated: 10,
      calculationTimeMs: 1,
    })

    renderAt('/projects/7')
    await userEvent.click(await screen.findByRole('button', { name: 'Suggest tower' }))
    await userEvent.click(await screen.findByRole('button', { name: 'dismiss suggestion' }))

    expect(screen.queryByText(/preview of/)).toBeNull()
    expect(towers.createTower).not.toHaveBeenCalled()
  })

  it('explains when there is nothing to suggest', async () => {
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1)])
    towers.fetchTowerTypes.mockResolvedValue([])
    suggestMock.requestSuggestion.mockResolvedValue({
      found: false,
      message: 'No dead zones: the whole project area already has coverage.',
      tower: null,
      coverageBeforePercent: 100,
      coverageAfterPercent: 100,
      coverageGainPercent: 0,
      addedCost: 0,
      deadZone: null,
      candidatesEvaluated: 0,
      calculationTimeMs: 1,
    })

    renderAt('/projects/7')
    await userEvent.click(await screen.findByRole('button', { name: 'Suggest tower' }))

    expect(
      await screen.findByText('No dead zones: the whole project area already has coverage.'),
    ).toBeTruthy()
    expect(screen.queryByText(/preview of/)).toBeNull()
  })

  it('duplicates the plan and opens the comparison of original and copy', async () => {
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1)])
    towers.fetchTowerTypes.mockResolvedValue([])
    projects.duplicateProject.mockResolvedValue({
      ...PROJECT,
      id: 12,
      name: 'Trivandrum 5G – Plan B',
    })

    renderAt('/projects/7')
    await userEvent.click(await screen.findByRole('button', { name: 'Duplicate as new plan' }))

    expect(projects.duplicateProject).toHaveBeenCalledWith(7)
    expect(await screen.findByText('Compare page')).toBeTruthy()
    expect(router.state.location.search).toBe('?a=7&b=12')
  })

  it('draws, renames and deletes a no-build zone', async () => {
    const zone: NoBuildZone = {
      id: 4,
      projectId: 7,
      name: 'Sea',
      ...SEA_BOUNDS,
      createdAt: '2026-12-01T10:00:00Z',
      updatedAt: '2026-12-01T10:00:00Z',
    }
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1)])
    towers.fetchTowerTypes.mockResolvedValue([])
    zonesMock.createZone.mockResolvedValue(zone)
    zonesMock.updateZone.mockResolvedValue({ ...zone, name: 'Arabian Sea' })
    zonesMock.deleteZone.mockResolvedValue(undefined)

    renderAt('/projects/7')
    const drawButton = await screen.findByRole('button', { name: 'Draw no-build zone' })
    expect(zonesMock.fetchZones).toHaveBeenCalledWith(7)
    expect(screen.queryByRole('button', { name: 'draw sea zone' })).toBeNull()

    // The header button switches the map into drawing mode (and back)
    await userEvent.click(drawButton)
    expect(screen.getByRole('button', { name: 'Cancel drawing' })).toBeTruthy()
    await userEvent.click(screen.getByRole('button', { name: 'draw sea zone' }))

    expect(zonesMock.createZone).toHaveBeenCalledWith(7, { name: 'Sea', ...SEA_BOUNDS })
    expect(await screen.findByText('1 tower · 1 no-build zone')).toBeTruthy()
    expect(screen.getByTestId('map-zones').textContent).toBe('Sea')
    expect(screen.getByRole('button', { name: 'Draw no-build zone' })).toBeTruthy()

    // Rename keeps the bounds and only changes the name
    await userEvent.click(screen.getByRole('button', { name: 'rename zone' }))
    expect(zonesMock.updateZone).toHaveBeenCalledWith(7, 4, { name: 'Arabian Sea', ...SEA_BOUNDS })
    await waitFor(() => expect(screen.getByTestId('map-zones').textContent).toBe('Arabian Sea'))

    await userEvent.click(screen.getByRole('button', { name: 'delete zone' }))
    expect(zonesMock.deleteZone).toHaveBeenCalledWith(7, 4)
    await waitFor(() => expect(screen.getByTestId('map-zones').textContent).toBe('no zones'))
    expect(screen.getByText('1 tower')).toBeTruthy()
  })

  it('keeps the page usable when the map crashes', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    mapShouldCrash = true
    projects.fetchProject.mockResolvedValue(PROJECT)
    towers.fetchTowers.mockResolvedValue([tower(1)])
    towers.fetchTowerTypes.mockResolvedValue([])

    renderAt('/projects/7')

    expect(await screen.findByText('The map could not be displayed')).toBeTruthy()
    // The rest of the page still works
    expect(screen.getByRole('button', { name: /Tower 1/ })).toBeTruthy()
    expect(screen.getByRole('region', { name: 'Coverage summary' })).toBeTruthy()

    mapShouldCrash = false
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }))
    expect(screen.getByTestId('map')).toBeTruthy()
  })

  it('explains a missing project', async () => {
    projects.fetchProject.mockRejectedValue(httpError(404))
    towers.fetchTowers.mockRejectedValue(httpError(404))

    renderAt('/projects/99')

    expect(await screen.findByRole('heading', { name: 'Project not found' })).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Back to projects' })).toBeTruthy()
  })

  it("explains that another user's project cannot be opened", async () => {
    projects.fetchProject.mockRejectedValue(httpError(403))
    towers.fetchTowers.mockRejectedValue(httpError(403))

    renderAt('/projects/8')

    expect(await screen.findByRole('heading', { name: 'No access' })).toBeTruthy()
  })

  it('offers a retry for other errors', async () => {
    projects.fetchProject.mockRejectedValueOnce(httpError(500)).mockResolvedValueOnce(PROJECT)
    towers.fetchTowers.mockResolvedValue([])
    towers.fetchTowerTypes.mockResolvedValue([])

    renderAt('/projects/7')

    await userEvent.click(await screen.findByRole('button', { name: 'Try again' }))
    expect(await screen.findByText('0 towers')).toBeTruthy()
  })

  it('rejects links that are not a project id', () => {
    renderAt('/projects/abc')

    expect(screen.getByRole('heading', { name: 'Project not found' })).toBeTruthy()
  })
})
