import type { TowerRequest } from '../towers/types'

/** Response of POST /api/v1/projects/{id}/suggest (matches the Java SuggestionResponse). */
export interface Suggestion {
  /** false when there is nothing to improve; `message` says why. */
  found: boolean
  message: string
  /** The proposed tower, ready to post to the tower API; null when not found. */
  tower: TowerRequest | null
  coverageBeforePercent: number
  coverageAfterPercent: number
  /** after − before, in percentage points. */
  coverageGainPercent: number
  /** Indian rupees. */
  addedCost: number
  deadZone: {
    cellCount: number
    areaKm2: number
    centerLatitude: number
    centerLongitude: number
  } | null
  candidatesEvaluated: number
  calculationTimeMs: number
}
