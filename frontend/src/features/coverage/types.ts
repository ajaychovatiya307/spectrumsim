import type { TowerType } from '../towers/types'

/** Shapes of GET /api/v1/projects/{id}/coverage (match the Java CoverageResponse). */

export type CoverageLevel = 'STRONG' | 'WEAK' | 'NONE'

export interface CoverageCell {
  latitude: number
  longitude: number
  /** Strongest received power in dBm; null when no tower reaches the cell. */
  signalDbm: number | null
  level: CoverageLevel
}

export interface CoverageSummary {
  towerCount: number
  /** Every tower type, also with 0. */
  towersByType: Record<TowerType, number>
  /** Indian rupees. */
  totalCost: number
  totalCells: number
  strongCells: number
  weakCells: number
  deadZoneCells: number
  /** STRONG + WEAK share, 0-100. */
  coveragePercent: number
  /** STRONG share, 0-100. */
  strongCoveragePercent: number
  rows: number
  columns: number
  cellSizeMeters: number
  calculationTimeMs: number
  calculatedAt: string
  /** Received power at or above this is STRONG (dBm). */
  strongThresholdDbm: number
  /** Received power at or above this is WEAK; below is NONE (dBm). */
  weakThresholdDbm: number
}

export interface Coverage {
  projectId: number
  summary: CoverageSummary
  /** Row by row from the south-west corner. */
  cells: CoverageCell[]
}
