/** Shapes of the no-build zone API (match the Java DTOs). */

export interface Bounds {
  minLat: number
  minLng: number
  maxLat: number
  maxLng: number
}

export interface NoBuildZone extends Bounds {
  id: number
  projectId: number
  name: string
  createdAt: string
  updatedAt: string
}

export interface NoBuildZoneRequest extends Bounds {
  name: string
}
