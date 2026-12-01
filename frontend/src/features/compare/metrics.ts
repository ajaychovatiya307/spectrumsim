import type { CoverageSummary } from '../coverage/types'
import { areaSizeKm } from '../projects/format'
import type { Project } from '../projects/types'

/** The numbers a planner compares between two plans. */
export interface PlanMetrics {
  coveragePercent: number
  strongCoveragePercent: number
  coveredKm2: number
  deadZoneKm2: number
  towerCount: number
  totalCost: number
  /** Rupees per km² with signal; null when nothing is covered (division by zero). */
  costPerCoveredKm2: number | null
}

export function planMetrics(project: Project, summary: CoverageSummary): PlanMetrics {
  const { widthKm, heightKm } = areaSizeKm(project)
  const areaKm2 = widthKm * heightKm
  const coveredKm2 = (summary.coveragePercent / 100) * areaKm2
  return {
    coveragePercent: summary.coveragePercent,
    strongCoveragePercent: summary.strongCoveragePercent,
    coveredKm2,
    deadZoneKm2: (summary.deadZoneCells / summary.totalCells) * areaKm2,
    towerCount: summary.towerCount,
    totalCost: summary.totalCost,
    costPerCoveredKm2: coveredKm2 > 0 ? summary.totalCost / coveredKm2 : null,
  }
}

export type Better = 'higher' | 'lower'
export type Winner = 'a' | 'b' | 'tie' | null

/**
 * Which plan is better for one metric. Values that differ by less than `tolerance` are a tie, so rounding
 * noise does not crown a winner. null when a value is missing.
 */
export function winner(
  a: number | null,
  b: number | null,
  better: Better,
  tolerance = 1e-9,
): Winner {
  if (a === null || b === null) return null
  if (Math.abs(a - b) <= tolerance) return 'tie'
  const aWins = better === 'higher' ? a > b : a < b
  return aWins ? 'a' : 'b'
}
