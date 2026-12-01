import type { LatLng } from 'leaflet'
import { useEffect, useState } from 'react'
import { Popup, Rectangle, useMap, useMapEvents } from 'react-leaflet'
import { boundsFromCorners } from './geometry'
import type { Bounds, NoBuildZone } from './types'
import { ZoneDetails } from './ZoneForms'
import './zones.css'

const HATCH_ID = 'no-build-hatch'
const SVG_NS = 'http://www.w3.org/2000/svg'
/** Drags smaller than this many pixels are treated as accidental clicks, not zones. */
const MIN_DRAG_PX = 8

const toLeafletBounds = (b: Bounds): [[number, number], [number, number]] => [
  [b.minLat, b.minLng],
  [b.maxLat, b.maxLng],
]

/**
 * Adds a diagonal hatch <pattern> to Leaflet's SVG overlay once, so zone rectangles can use it as their fill
 * (see zones.css). Leaflet draws all vector shapes into one shared <svg>.
 */
function HatchPattern({ zoneCount }: { zoneCount: number }) {
  const map = useMap()
  useEffect(() => {
    const svg = map.getPanes().overlayPane.querySelector('svg')
    if (!svg || svg.querySelector(`#${HATCH_ID}`)) return
    const defs = document.createElementNS(SVG_NS, 'defs')
    const pattern = document.createElementNS(SVG_NS, 'pattern')
    pattern.setAttribute('id', HATCH_ID)
    pattern.setAttribute('patternUnits', 'userSpaceOnUse')
    pattern.setAttribute('width', '8')
    pattern.setAttribute('height', '8')
    pattern.setAttribute('patternTransform', 'rotate(45)')
    const background = document.createElementNS(SVG_NS, 'rect')
    background.setAttribute('width', '8')
    background.setAttribute('height', '8')
    background.setAttribute('fill', 'rgba(148, 163, 184, 0.30)')
    const line = document.createElementNS(SVG_NS, 'line')
    line.setAttribute('x1', '0')
    line.setAttribute('y1', '0')
    line.setAttribute('x2', '0')
    line.setAttribute('y2', '8')
    line.setAttribute('stroke', 'rgba(71, 85, 105, 0.75)')
    line.setAttribute('stroke-width', '3')
    pattern.append(background, line)
    defs.append(pattern)
    svg.prepend(defs)
  }, [map, zoneCount])
  return null
}

/** Existing zones: grey hatched rectangles; clicking one opens rename / delete. */
export function NoBuildZoneLayer({
  zones,
  onRename,
  onDelete,
}: {
  zones: NoBuildZone[]
  onRename: (zone: NoBuildZone, name: string) => Promise<void>
  onDelete: (zone: NoBuildZone) => Promise<void>
}) {
  return (
    <>
      <HatchPattern zoneCount={zones.length} />
      {zones.map((zone) => (
        <Rectangle
          key={zone.id}
          bounds={toLeafletBounds(zone)}
          pathOptions={{
            className: 'no-build-zone',
            color: '#475569',
            weight: 2,
            dashArray: '6 4',
          }}
          // A click on a zone opens its popup and must not also start "add a tower here"
          bubblingMouseEvents={false}
        >
          <Popup minWidth={240}>
            <ZoneDetails zone={zone} onRename={onRename} onDelete={onDelete} />
          </Popup>
        </Rectangle>
      ))}
    </>
  )
}

/**
 * Drawing mode: press, drag and release to draw a rectangle. Map panning is off while drawing so the drag
 * draws instead of moving the map; Esc cancels. Tiny drags are ignored as accidental clicks.
 */
export function DrawZoneHandler({
  onDrawn,
  onCancel,
}: {
  onDrawn: (bounds: Bounds) => void
  onCancel: () => void
}) {
  const map = useMap()
  const [start, setStart] = useState<LatLng | null>(null)
  const [current, setCurrent] = useState<LatLng | null>(null)

  useEffect(() => {
    map.dragging.disable()
    map.getContainer().classList.add('drawing-zone')
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onCancel()
    }
    document.addEventListener('keydown', onKey)
    return () => {
      map.dragging.enable()
      map.getContainer().classList.remove('drawing-zone')
      document.removeEventListener('keydown', onKey)
    }
  }, [map, onCancel])

  useMapEvents({
    mousedown(event) {
      setStart(event.latlng)
      setCurrent(event.latlng)
    },
    mousemove(event) {
      if (start) setCurrent(event.latlng)
    },
    mouseup(event) {
      if (!start) return
      const a = map.latLngToContainerPoint(start)
      const b = map.latLngToContainerPoint(event.latlng)
      setStart(null)
      setCurrent(null)
      if (Math.abs(a.x - b.x) < MIN_DRAG_PX || Math.abs(a.y - b.y) < MIN_DRAG_PX) return
      onDrawn(boundsFromCorners(start, event.latlng))
    },
  })

  if (!start || !current) return null
  return (
    <Rectangle
      bounds={[
        [start.lat, start.lng],
        [current.lat, current.lng],
      ]}
      pathOptions={{ color: '#475569', weight: 2, dashArray: '6 4', fillOpacity: 0.15 }}
      interactive={false}
    />
  )
}
