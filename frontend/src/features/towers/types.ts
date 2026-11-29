/** Shapes of the backend tower API (match the Java DTOs). */

export type TowerType = 'FIVE_G_MMWAVE' | 'FIVE_G_MIDBAND' | 'FOUR_G_LTE'

export interface Tower {
  id: number
  projectId: number
  name: string
  latitude: number
  longitude: number
  type: TowerType
  frequencyMHz: number
  transmitPowerDbm: number
  rangeKm: number
  /** Indian rupees. */
  cost: number
  createdAt: string
  updatedAt: string
}

/** Optional values are filled from the tower type's defaults by the backend. */
export interface TowerRequest {
  name: string
  latitude: number
  longitude: number
  type: TowerType
  frequencyMHz?: number
  transmitPowerDbm?: number
  rangeKm?: number
  cost?: number
}

/** A tower type with its defaults (GET /tower-types). */
export interface TowerTypeInfo {
  type: TowerType
  label: string
  frequencyMHz: number
  transmitPowerDbm: number
  rangeKm: number
  cost: number
}
