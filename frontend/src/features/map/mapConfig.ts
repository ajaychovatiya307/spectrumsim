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
