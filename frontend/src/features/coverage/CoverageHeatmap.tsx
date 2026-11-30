import type { Layer } from 'leaflet'
import { HeatLayer } from 'leaflet.heat'
import { useEffect, useMemo, useRef } from 'react'
import { Pane, useMap } from 'react-leaflet'
import {
  COVERAGE_COLORS,
  COVERAGE_LEVELS,
  heatPointsByLevel,
  heatRadius,
  type HeatPoint,
} from './heatmap'
import type { Coverage, CoverageLevel } from './types'

interface CoverageHeatmapProps {
  coverage: Coverage
}

/** Below the project outline and tower markers (overlay pane 400, markers 600), above the map tiles (200). */
const PANE_Z_INDEX: Record<CoverageLevel, number> = { NONE: 350, WEAK: 351, STRONG: 352 }
/** Semi-transparent so streets and place names stay readable under the colours. */
const PANE_OPACITY = 0.5

const paneName = (level: CoverageLevel) => `coverage-${level.toLowerCase()}`

/**
 * Coverage heatmap: one single-colour leaflet.heat layer per level (red, yellow, green), stacked so stronger
 * levels are drawn on top. See heatmap.ts for why one layer per level.
 */
export default function CoverageHeatmap({ coverage }: CoverageHeatmapProps) {
  return (
    <>
      {COVERAGE_LEVELS.map((level) => (
        <Pane
          key={level}
          name={paneName(level)}
          style={{ zIndex: PANE_Z_INDEX[level], opacity: PANE_OPACITY, pointerEvents: 'none' }}
        >
          <LevelLayer level={level} coverage={coverage} />
        </Pane>
      ))}
    </>
  )
}

function LevelLayer({ level, coverage }: { level: CoverageLevel; coverage: Coverage }) {
  const map = useMap()
  const layerRef = useRef<HeatLayer | null>(null)
  const points: HeatPoint[] = useMemo(
    () => heatPointsByLevel(coverage.cells)[level],
    [coverage.cells, level],
  )
  const cellSizeMeters = coverage.summary.cellSizeMeters

  // Create the layer once per level and remove it when the heatmap is hidden
  useEffect(() => {
    const color = COVERAGE_COLORS[level]
    const layer = new HeatLayer([], {
      pane: paneName(level),
      // Every pixel gets the same colour; only the opacity varies (soft edges)
      gradient: { 0: color, 1: color },
      max: 1,
      minOpacity: 0,
      // Without this, leaflet.heat fades points when zoomed out; coverage must look the same at every zoom
      maxZoom: 0,
      ...heatRadius(cellSizeMeters, map.getCenter().lat, map.getZoom()),
    })
    // leaflet.heat 1.x declares its class against Leaflet 2's generic Layer type; at runtime it is a normal
    // Leaflet 1.9 layer, so it is added and removed through the map with the 1.9 Layer type
    const asLayer = layer as unknown as Layer
    map.addLayer(asLayer)
    layerRef.current = layer

    const resize = () =>
      layer.setOptions(heatRadius(cellSizeMeters, map.getCenter().lat, map.getZoom()))
    map.on('zoomend', resize)
    return () => {
      map.off('zoomend', resize)
      map.removeLayer(asLayer)
      layerRef.current = null
    }
  }, [map, level, cellSizeMeters])

  // New coverage: replace the points without recreating the layer
  useEffect(() => {
    layerRef.current?.setLatLngs(points)
  }, [points])

  return null
}
