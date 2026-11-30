import type { CoverageCell, CoverageLevel } from './types'

/**
 * Heatmap helpers (pure functions, no Leaflet), so they are easy to test.
 *
 * Why one layer per level instead of one multi-colour heatmap: a heatmap picks each pixel's colour from the
 * combined opacity of overlapping points. Two faint "no coverage" points overlapping would add up and turn
 * yellow, and no setting fixes that at every zoom. With one single-colour layer per level, overlaps only make
 * a layer more solid; they can never change its colour.
 */

export const COVERAGE_LEVELS: CoverageLevel[] = ['NONE', 'WEAK', 'STRONG']

export const COVERAGE_COLORS: Record<CoverageLevel, string> = {
  STRONG: '#16a34a', // green
  WEAK: '#eab308', // yellow
  NONE: '#dc2626', // red
}

export const COVERAGE_LABELS: Record<CoverageLevel, string> = {
  STRONG: 'Strong',
  WEAK: 'Weak',
  NONE: 'No coverage',
}

/** Leaflet heat point: [latitude, longitude, intensity]. */
export type HeatPoint = [number, number, number]

/** Cell centres grouped by level, ready for one heat layer each. */
export function heatPointsByLevel(cells: CoverageCell[]): Record<CoverageLevel, HeatPoint[]> {
  const points: Record<CoverageLevel, HeatPoint[]> = { STRONG: [], WEAK: [], NONE: [] }
  for (const cell of cells) {
    points[cell.level].push([cell.latitude, cell.longitude, 1])
  }
  return points
}

/** Web Mercator: ground metres covered by one screen pixel at a latitude and zoom level. */
export function metersPerPixel(latitude: number, zoom: number): number {
  const EARTH_CIRCUMFERENCE_M = 40_075_016.686
  return (EARTH_CIRCUMFERENCE_M * Math.cos((latitude * Math.PI) / 180)) / 2 ** (zoom + 8)
}

/**
 * Point size in pixels so neighbouring cells just merge into a smooth surface: radius 70 % and blur 50 % of
 * the distance between cell centres on screen. Recomputed on every zoom, because a 200 m cell is 4 px wide
 * zoomed out but 300 px wide zoomed in. At least 1 px so tiny cells stay visible.
 */
export function heatRadius(cellSizeMeters: number, latitude: number, zoom: number) {
  const spacingPx = cellSizeMeters / metersPerPixel(latitude, zoom)
  return {
    radius: Math.max(1, spacingPx * 0.7),
    blur: Math.max(1, spacingPx * 0.5),
  }
}
