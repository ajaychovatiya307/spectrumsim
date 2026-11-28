import type { LatLngTuple } from 'leaflet'

/** Default map center: Trivandrum (Thiruvananthapuram), Kerala, India. */
export const TRIVANDRUM_CENTER: LatLngTuple = [8.5241, 76.9366]

/** City-level zoom: whole city visible, streets readable. */
export const DEFAULT_ZOOM = 13

/**
 * OpenStreetMap tiles. Fine for development and low-traffic demos; the attribution is required
 * by the OSM tile usage policy. Heavy production use should switch to a dedicated tile provider.
 */
export const TILE_LAYER = {
  url: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
  attribution:
    '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
  maxZoom: 19,
} as const
