import type { Bounds } from './types'

interface LatLngLike {
  lat: number
  lng: number
}

/** Rectangle from two dragged corners, in any direction (south-west to north-east or the other way). */
export function boundsFromCorners(a: LatLngLike, b: LatLngLike): Bounds {
  return {
    minLat: Math.min(a.lat, b.lat),
    minLng: Math.min(a.lng, b.lng),
    maxLat: Math.max(a.lat, b.lat),
    maxLng: Math.max(a.lng, b.lng),
  }
}

/**
 * Cuts a drawn rectangle to the project area (zones must lie inside it) and rounds to 6 decimals (~0.1 m).
 * Returns null when nothing is left, i.e. the rectangle was drawn completely outside the project.
 */
export function clampToArea(bounds: Bounds, area: Bounds): Bounds | null {
  const round = (value: number) => Math.round(value * 1e6) / 1e6
  const clamped = {
    minLat: round(Math.max(bounds.minLat, area.minLat)),
    minLng: round(Math.max(bounds.minLng, area.minLng)),
    maxLat: round(Math.min(bounds.maxLat, area.maxLat)),
    maxLng: round(Math.min(bounds.maxLng, area.maxLng)),
  }
  return clamped.minLat < clamped.maxLat && clamped.minLng < clamped.maxLng ? clamped : null
}

export function isInside(bounds: Bounds, lat: number, lng: number): boolean {
  return (
    lat >= bounds.minLat && lat <= bounds.maxLat && lng >= bounds.minLng && lng <= bounds.maxLng
  )
}

export function centerOf(bounds: Bounds): [number, number] {
  return [(bounds.minLat + bounds.maxLat) / 2, (bounds.minLng + bounds.maxLng) / 2]
}
