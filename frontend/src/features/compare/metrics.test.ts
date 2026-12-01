import { describe, expect, it } from 'vitest'
import type { CoverageSummary } from '../coverage/types'
import type { Project } from '../projects/types'
import { planMetrics, winner } from './metrics'

/** 22.0 × 22.3 km = 490.22 km² */
const PROJECT: Project = {
  id: 1,
  name: 'Plan A',
  description: null,
  minLat: 8.42,
  minLng: 76.84,
  maxLat: 8.62,
  maxLng: 77.04,
  towerCount: 6,
  createdAt: '2026-12-01T10:00:00Z',
  updatedAt: '2026-12-01T10:00:00Z',
}

function summary(
  coveragePercent: number,
  totalCost: number,
  deadZoneCells: number,
): CoverageSummary {
  return {
    towerCount: 6,
    towersByType: { FIVE_G_MMWAVE: 2, FIVE_G_MIDBAND: 2, FOUR_G_LTE: 2 },
    totalCost,
    totalCells: 12320,
    strongCells: 0,
    weakCells: 0,
    deadZoneCells,
    coveragePercent,
    strongCoveragePercent: 15,
    rows: 112,
    columns: 110,
    cellSizeMeters: 200,
    calculationTimeMs: 1,
    calculatedAt: '2026-12-01T10:00:00Z',
    strongThresholdDbm: -85,
    weakThresholdDbm: -100,
  }
}

describe('planMetrics', () => {
  it('derives covered area, dead-zone area and cost per covered km²', () => {
    const metrics = planMetrics(PROJECT, summary(50, 15_000_000, 6160))

    expect(metrics.coveredKm2).toBeCloseTo(245.11, 1) // half of 490.22 km²
    expect(metrics.deadZoneKm2).toBeCloseTo(245.11, 1) // 6 160 of 12 320 cells
    expect(metrics.costPerCoveredKm2).toBeCloseTo(61_197.59, 1) // ₹1.5 Cr / 245.108 km²
  })

  it('has no cost per covered km² when nothing is covered', () => {
    expect(planMetrics(PROJECT, summary(0, 0, 12320)).costPerCoveredKm2).toBeNull()
  })
})

describe('winner', () => {
  it('prefers higher or lower values depending on the metric', () => {
    expect(winner(48.4, 32.3, 'higher')).toBe('a')
    expect(winner(48.4, 62.2, 'higher')).toBe('b')
    expect(winner(15_000_000, 17_500_000, 'lower')).toBe('a')
  })

  it('calls equal values a tie and missing values undecided', () => {
    expect(winner(40, 40, 'higher')).toBe('tie')
    expect(winner(40.00000001, 40, 'higher', 0.01)).toBe('tie')
    expect(winner(null, 40, 'lower')).toBeNull()
  })
})
