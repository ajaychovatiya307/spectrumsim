import L from 'leaflet'
import type { TowerType } from './types'
import './towerMarker.css'

interface TowerStyle {
  /** Name shown in legends and lists. */
  label: string
  /** Text inside the marker. */
  badge: string
  color: string
}

/** One colour and badge per tower type, used by markers, the legend and the tower list. */
export const TOWER_STYLES: Record<TowerType, TowerStyle> = {
  FIVE_G_MMWAVE: { label: '5G mmWave', badge: 'mm', color: '#7c3aed' },
  FIVE_G_MIDBAND: { label: '5G Mid-band', badge: '5G', color: '#0b6bcb' },
  FOUR_G_LTE: { label: '4G LTE', badge: '4G', color: '#c2410c' },
}

export const TOWER_TYPES = Object.keys(TOWER_STYLES) as TowerType[]

const iconCache = new Map<string, L.DivIcon>()

/**
 * Leaflet marker icon for a tower: a coloured circle with a short badge. Built from HTML/CSS (divIcon),
 * so no image files are needed. Icons are cached because Leaflet compares them by reference.
 */
export function towerIcon(type: TowerType, selected = false): L.DivIcon {
  const key = `${type}:${selected}`
  let icon = iconCache.get(key)
  if (!icon) {
    const style = TOWER_STYLES[type]
    icon = L.divIcon({
      className: 'tower-marker-wrapper',
      html: `<span class="tower-marker${selected ? ' tower-marker--selected' : ''}" style="--tower-color:${style.color}">${style.badge}</span>`,
      iconSize: [32, 32],
      iconAnchor: [16, 16],
      popupAnchor: [0, -16],
    })
    iconCache.set(key, icon)
  }
  return icon
}
