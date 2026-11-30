import { cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as coverageApi from '../features/coverage/coverageApi'
import type { Coverage } from '../features/coverage/types'
import * as projectsApi from '../features/projects/projectsApi'
import type { Project } from '../features/projects/types'
import ComparePage from './ComparePage'

vi.mock('../features/coverage/coverageApi')
vi.mock('../features/projects/projectsApi')
const coverage = vi.mocked(coverageApi)
const projects = vi.mocked(projectsApi)

/** Same 490.22 km² area for both plans. */
function project(id: number, name: string): Project {
  return {
    id,
    name,
    description: null,
    minLat: 8.42,
    minLng: 76.84,
    maxLat: 8.62,
    maxLng: 77.04,
    towerCount: 0,
    createdAt: '2026-12-01T10:00:00Z',
    updatedAt: '2026-12-01T10:00:00Z',
  }
}

function coverageOf(id: number, percent: number, cost: number, lte: number): Coverage {
  return {
    projectId: id,
    summary: {
      towerCount: 6 + lte,
      towersByType: { FIVE_G_MMWAVE: 2, FIVE_G_MIDBAND: 2, FOUR_G_LTE: 2 + lte },
      totalCost: cost,
      totalCells: 12320,
      strongCells: 0,
      weakCells: 0,
      deadZoneCells: Math.round(12320 * (1 - percent / 100)),
      coveragePercent: percent,
      strongCoveragePercent: percent / 2,
      rows: 112,
      columns: 110,
      cellSizeMeters: 200,
      calculationTimeMs: 1,
      calculatedAt: '2026-12-01T10:00:00Z',
      strongThresholdDbm: -85,
      weakThresholdDbm: -100,
    },
    cells: [],
  }
}

function renderAt(path: string) {
  const router = createMemoryRouter([{ path: '/compare', element: <ComparePage /> }], {
    initialEntries: [path],
  })
  render(<RouterProvider router={router} />)
  return router
}

const row = (label: string) =>
  screen.getByRole('rowheader', { name: new RegExp(`^${label}`) }).closest('tr')!

describe('ComparePage', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    projects.fetchProjects.mockResolvedValue({
      content: [project(1, 'Trivandrum'), project(2, 'Trivandrum – Plan B')],
      page: 0,
      size: 100,
      totalElements: 2,
      totalPages: 1,
    })
    // Plan A: 48.4 % for ₹1.75 Cr; Plan B: 62.2 % for ₹2.00 Cr
    coverage.fetchCoverage.mockImplementation(async (id: number) =>
      id === 1 ? coverageOf(1, 48.4, 17_500_000, 1) : coverageOf(2, 62.2, 20_000_000, 2),
    )
  })
  afterEach(cleanup)

  it('compares the two plans from the URL side by side and marks the better value', async () => {
    renderAt('/compare?a=1&b=2')

    expect(await screen.findByRole('link', { name: 'Trivandrum – Plan B' })).toBeTruthy()
    await waitFor(() => expect(within(row('Coverage')).getByText('62.2%')).toBeTruthy())

    // Coverage: higher wins → Plan B
    expect(within(row('Coverage')).getAllByRole('cell')[1].textContent).toContain('better')
    // Total cost: lower wins → Plan A
    expect(within(row('Total cost')).getAllByRole('cell')[0].textContent).toBe('₹1,75,00,000better')
    // Cost per covered km²: A = ₹1.75 Cr / 237.26 km² = ₹73 757; B = ₹2.00 Cr / 304.91 km² = ₹65 592 → B
    const perKm2 = within(row('Cost per covered km²')).getAllByRole('cell')
    expect(perKm2[0].textContent).toBe('₹73,757')
    expect(perKm2[1].textContent).toBe('₹65,592better')
    expect(within(row('Towers per type')).getAllByRole('cell')[1].textContent).toContain('4G LTE 4')
  })

  it('lets the user pick plans and keeps the choice in the URL', async () => {
    const router = renderAt('/compare')

    const pickerA = await screen.findByLabelText('Plan A')
    await waitFor(() => expect((pickerA as HTMLSelectElement).disabled).toBe(false))
    await userEvent.selectOptions(pickerA, '1')
    await userEvent.selectOptions(screen.getByLabelText('Plan B'), '2')

    expect(router.state.location.search).toBe('?a=1&b=2')
    await waitFor(() => expect(within(row('Coverage')).getByText('48.4%')).toBeTruthy())
    // A project cannot be compared with itself
    const optionInB = within(screen.getByLabelText('Plan B')).getByRole('option', {
      name: 'Trivandrum',
    })
    expect((optionInB as HTMLOptionElement).disabled).toBe(true)
  })

  it('explains what to do with fewer than two projects', async () => {
    projects.fetchProjects.mockResolvedValue({
      content: [project(1, 'Only one')],
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
    })

    renderAt('/compare')

    expect(await screen.findByText(/You need at least two projects/)).toBeTruthy()
  })
})
