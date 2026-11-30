import { cleanup, render, screen, within } from '@testing-library/react'
import { afterEach, describe, expect, it } from 'vitest'
import type { Project } from '../projects/types'
import CoverageSummaryPanel from './CoverageSummaryPanel'
import type { Coverage } from './types'

/** 22.0 × 22.3 km ≈ 490.2 km² */
const PROJECT: Project = {
  id: 3,
  name: 'Trivandrum',
  description: null,
  minLat: 8.42,
  minLng: 76.84,
  maxLat: 8.62,
  maxLng: 77.04,
  towerCount: 6,
  createdAt: '2026-11-01T10:00:00Z',
  updatedAt: '2026-11-01T10:00:00Z',
}

/** Numbers as the API returned them for the test project with 6 towers. */
const COVERAGE: Coverage = {
  projectId: 3,
  summary: {
    towerCount: 6,
    towersByType: { FIVE_G_MMWAVE: 2, FIVE_G_MIDBAND: 2, FOUR_G_LTE: 2 },
    totalCost: 15000000,
    totalCells: 12320,
    strongCells: 1885,
    weakCells: 2101,
    deadZoneCells: 8334,
    coveragePercent: 32.4,
    strongCoveragePercent: 15.3,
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

describe('CoverageSummaryPanel', () => {
  afterEach(cleanup)

  it('shows the API numbers: coverage, strong share, dead zones, cost, towers per type', () => {
    render(<CoverageSummaryPanel project={PROJECT} coverage={COVERAGE} loading={false} error={null} />)

    expect(screen.getByText('32.4%')).toBeTruthy()
    expect(screen.getByText('15.3%')).toBeTruthy()
    expect(screen.getByText(/8,334 cells/)).toBeTruthy()
    // 8 334 / 12 320 of 490.22 km² = 331.61 km²
    expect(screen.getByText('≈ 331.6 km²')).toBeTruthy()
    expect(screen.getByText('₹1,50,00,000')).toBeTruthy()
    const types = within(screen.getByRole('list', { name: 'Towers per type' }))
    expect(types.getByText('5G mmWave').textContent).toBe('5G mmWave2')
    expect(types.getByText('4G LTE').textContent).toBe('4G LTE2')
    expect(screen.getByRole('img').getAttribute('aria-label')).toBe('15.3% strong, 17.1% weak')
  })

  it('keeps the numbers visible and marks them while a new result loads', () => {
    render(<CoverageSummaryPanel project={PROJECT} coverage={COVERAGE} loading error={null} />)

    expect(screen.getByText('Updating…')).toBeTruthy()
    expect(screen.getByText('32.4%')).toBeTruthy()
  })

  it('shows a placeholder before the first result', () => {
    render(<CoverageSummaryPanel project={PROJECT} coverage={null} loading error={null} />)

    expect(screen.getByText('Calculating coverage…')).toBeTruthy()
  })

  it('explains a failed calculation, keeping the last result if there is one', () => {
    const { rerender } = render(
      <CoverageSummaryPanel project={PROJECT} coverage={null} loading={false} error="Server down" />,
    )
    expect(screen.getByRole('alert').textContent).toBe('Coverage could not be calculated: Server down')

    rerender(
      <CoverageSummaryPanel project={PROJECT} coverage={COVERAGE} loading={false} error="Server down" />,
    )
    expect(screen.getByRole('alert').textContent).toBe('Showing the last result: Server down')
    expect(screen.getByText('32.4%')).toBeTruthy()
  })
})
