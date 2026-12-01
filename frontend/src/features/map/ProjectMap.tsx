import type { LatLngBoundsExpression, LeafletMouseEvent, Marker as LeafletMarker } from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { useCallback, useEffect, useRef, useState, type RefObject } from 'react'
import {
  MapContainer,
  Marker,
  Popup,
  Rectangle,
  ScaleControl,
  TileLayer,
  Tooltip,
  useMap,
  useMapEvents,
} from 'react-leaflet'
import { toApiError } from '../../api/apiError'
import CoverageHeatmap from '../coverage/CoverageHeatmap'
import CoverageLegend from '../coverage/CoverageLegend'
import type { Coverage } from '../coverage/types'
import type { Project } from '../projects/types'
import SuggestionLayer from '../suggest/SuggestionLayer'
import type { Suggestion } from '../suggest/types'
import NewTowerForm from '../towers/NewTowerForm'
import TowerDetails from '../towers/TowerDetails'
import { TOWER_STYLES, TOWER_TYPES, towerIcon } from '../towers/towerStyle'
import type { Tower, TowerRequest, TowerTypeInfo } from '../towers/types'
import { centerOf, clampToArea } from '../zones/geometry'
import { DrawZoneHandler, NoBuildZoneLayer } from '../zones/NoBuildZoneLayer'
import type { Bounds, NoBuildZone, NoBuildZoneRequest } from '../zones/types'
import { NewZoneForm } from '../zones/ZoneForms'
import { TILE_LAYER } from './mapConfig'
import './ProjectMap.css'

interface ProjectMapProps {
  project: Project
  towers: Tower[]
  towerTypes: TowerTypeInfo[]
  onCreateTower: (request: TowerRequest) => Promise<void>
  onMoveTower: (tower: Tower, latitude: number, longitude: number) => Promise<void>
  onDeleteTower: (tower: Tower) => Promise<void>
  /** The highlighted tower and where it was chosen ("list" makes the map fly to it). */
  selection: TowerSelection | null
  onSelectTower: (tower: Tower) => void
  /** Latest coverage result; null until the first one has loaded. */
  coverage: Coverage | null
  /** True while coverage is being recalculated after a change (the previous heatmap stays visible). */
  recalculating?: boolean
  /** A proposed tower to preview (dashed), with Accept / Dismiss in its popup. */
  suggestion?: Suggestion | null
  onAcceptSuggestion?: () => Promise<void>
  onDismissSuggestion?: () => void
  /** Rectangles where no tower may stand (grey hatched). */
  zones?: NoBuildZone[]
  /** True while the user drags a rectangle for a new no-build zone (map panning is off meanwhile). */
  drawingZone?: boolean
  onDrawingZoneChange?: (drawing: boolean) => void
  onCreateZone?: (request: NoBuildZoneRequest) => Promise<void>
  onRenameZone?: (zone: NoBuildZone, name: string) => Promise<void>
  onDeleteZone?: (zone: NoBuildZone) => Promise<void>
}

export interface TowerSelection {
  towerId: number
  source: 'list' | 'map'
}

const MESSAGE_DURATION_MS = 4000
/** Zoom level that shows a tower and its streets clearly. */
const FOCUS_ZOOM = 14
/** Leaflet fires a click right after the mouseup that ends a drawn rectangle; ignore it for this long. */
const IGNORE_CLICK_AFTER_DRAW_MS = 300
const noop = async () => {}

function isInside(project: Project, lat: number, lng: number): boolean {
  return (
    lat >= project.minLat && lat <= project.maxLat && lng >= project.minLng && lng <= project.maxLng
  )
}

/** Calls `onClick` for clicks on empty map (Leaflet does not report clicks on markers and popups here). */
function MapClickHandler({ onClick }: { onClick: (event: LeafletMouseEvent) => void }) {
  useMapEvents({ click: onClick })
  return null
}

/** Flies to a tower chosen in the side list and opens its popup once the animation ends. */
function FocusSelectedTower({
  selection,
  towers,
  markers,
}: {
  selection: TowerSelection | null
  towers: Tower[]
  /** The ref itself (not .current), so it is only read when the effect runs. */
  markers: RefObject<Map<number, LeafletMarker>>
}) {
  const map = useMap()
  useEffect(() => {
    if (!selection || selection.source !== 'list') return
    const tower = towers.find((t) => t.id === selection.towerId)
    if (!tower) return
    map.flyTo([tower.latitude, tower.longitude], Math.max(map.getZoom(), FOCUS_ZOOM), {
      duration: 0.6,
    })
    map.once('moveend', () => markers.current.get(tower.id)?.openPopup())
    // Only a new selection should move the map, not later tower edits
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selection, map])
  return null
}

/**
 * Interactive map of one project:
 * - click inside the dashed area → popup to add a tower,
 * - drag a marker → move the tower (snaps back if the move is not allowed),
 * - click a marker → details and delete,
 * - choose a tower in the side list → the map flies to it,
 * - in drawing mode, drag a rectangle → a new no-build zone; click a zone → rename / delete.
 */
export default function ProjectMap({
  project,
  towers,
  towerTypes,
  onCreateTower,
  onMoveTower,
  onDeleteTower,
  selection,
  onSelectTower,
  coverage,
  recalculating = false,
  suggestion = null,
  onAcceptSuggestion = async () => {},
  onDismissSuggestion = () => {},
  zones = [],
  drawingZone = false,
  onDrawingZoneChange = () => {},
  onCreateZone = noop,
  onRenameZone = noop,
  onDeleteZone = noop,
}: ProjectMapProps) {
  // Leaflet marker objects by tower id, so the list can open a tower's popup
  const markers = useRef(new Map<number, LeafletMarker>())
  const [draft, setDraft] = useState<{ lat: number; lng: number } | null>(null)
  const [message, setMessage] = useState<string | null>(null)
  const [showCoverage, setShowCoverage] = useState(true)
  // A drawn rectangle waiting for a name
  const [draftZone, setDraftZone] = useState<Bounds | null>(null)
  const ignoreClicksUntil = useRef(0)

  // Hide the message after a few seconds
  useEffect(() => {
    if (!message) return
    const timer = window.setTimeout(() => setMessage(null), MESSAGE_DURATION_MS)
    return () => window.clearTimeout(timer)
  }, [message])

  const bounds: LatLngBoundsExpression = [
    [project.minLat, project.minLng],
    [project.maxLat, project.maxLng],
  ]

  function handleMapClick(event: LeafletMouseEvent) {
    if (drawingZone || Date.now() < ignoreClicksUntil.current) return
    const { lat, lng } = event.latlng
    if (!isInside(project, lat, lng)) {
      setDraft(null)
      setMessage('Click inside the dashed project area to add a tower.')
      return
    }
    setMessage(null)
    setDraft({ lat, lng })
  }

  // Stable, so the draw handler does not re-register its Esc listener on every render
  const stopDrawing = useCallback(() => onDrawingZoneChange(false), [onDrawingZoneChange])

  function handleZoneDrawn(drawn: Bounds) {
    ignoreClicksUntil.current = Date.now() + IGNORE_CLICK_AFTER_DRAW_MS
    stopDrawing()
    // Zones must lie inside the project, so the part outside is cut off
    const zone = clampToArea(drawn, project)
    if (!zone) {
      setMessage('Draw the no-build zone inside the dashed project area.')
      return
    }
    setDraft(null)
    setDraftZone(zone)
  }

  function handleDragEnd(tower: Tower, marker: LeafletMarker) {
    const { lat, lng } = marker.getLatLng()
    const snapBack = () => marker.setLatLng([tower.latitude, tower.longitude])
    if (!isInside(project, lat, lng)) {
      snapBack()
      setMessage('Towers must stay inside the project area.')
      return
    }
    onMoveTower(tower, lat, lng).catch((error: unknown) => {
      snapBack()
      setMessage(`Could not move “${tower.name}”: ${toApiError(error).message}`)
    })
  }

  return (
    <div className="project-map">
      <MapContainer
        bounds={bounds}
        boundsOptions={{ padding: [24, 24] }}
        // Quarter zoom steps let the project area fill the screen instead of snapping a level too far out
        zoomSnap={0.25}
        zoomDelta={0.5}
        wheelPxPerZoomLevel={120}
        scrollWheelZoom
        className="project-map__map"
      >
        <TileLayer
          url={TILE_LAYER.url}
          attribution={TILE_LAYER.attribution}
          maxZoom={TILE_LAYER.maxZoom}
        />
        <Rectangle
          bounds={bounds}
          pathOptions={{ color: '#102a43', weight: 2, dashArray: '8 6', fillOpacity: 0.04 }}
          interactive={false}
        />
        {coverage && showCoverage && <CoverageHeatmap coverage={coverage} />}
        <NoBuildZoneLayer zones={zones} onRename={onRenameZone} onDelete={onDeleteZone} />
        <MapClickHandler onClick={handleMapClick} />
        {drawingZone && <DrawZoneHandler onDrawn={handleZoneDrawn} onCancel={stopDrawing} />}
        <FocusSelectedTower selection={selection} towers={towers} markers={markers} />

        {towers.map((tower) => (
          <Marker
            key={tower.id}
            position={[tower.latitude, tower.longitude]}
            icon={towerIcon(tower.type, tower.id === selection?.towerId)}
            title={tower.name}
            ref={(marker) => {
              if (marker) markers.current.set(tower.id, marker)
              else markers.current.delete(tower.id)
            }}
            // While drawing a zone, a press on a marker should not move the tower
            draggable={!drawingZone}
            // Pan the map when a marker is dragged to the edge
            autoPan
            eventHandlers={{
              dragend: (event) => handleDragEnd(tower, event.target as LeafletMarker),
              click: () => onSelectTower(tower),
            }}
          >
            <Tooltip direction="top" offset={[0, -16]}>
              {tower.name}
            </Tooltip>
            <Popup minWidth={240}>
              <TowerDetails tower={tower} onDelete={onDeleteTower} />
            </Popup>
          </Marker>
        ))}

        {draft && (
          <Popup
            position={[draft.lat, draft.lng]}
            minWidth={260}
            eventHandlers={{ remove: () => setDraft(null) }}
          >
            <NewTowerForm
              // A new click starts a fresh form
              key={`${draft.lat},${draft.lng}`}
              position={draft}
              towerTypes={towerTypes}
              defaultName={`Tower ${towers.length + 1}`}
              onCreate={async (request) => {
                await onCreateTower(request)
                setDraft(null)
              }}
              onCancel={() => setDraft(null)}
            />
          </Popup>
        )}
        {draftZone && (
          <>
            <Rectangle
              bounds={[
                [draftZone.minLat, draftZone.minLng],
                [draftZone.maxLat, draftZone.maxLng],
              ]}
              pathOptions={{ className: 'no-build-zone', color: '#475569', dashArray: '6 4' }}
              interactive={false}
            />
            <Popup
              position={centerOf(draftZone)}
              minWidth={260}
              // The click Leaflet fires right after the drag must not close it; Cancel or × does
              closeOnClick={false}
              eventHandlers={{ remove: () => setDraftZone(null) }}
            >
              <NewZoneForm
                defaultName={`No-build zone ${zones.length + 1}`}
                onSave={async (name) => {
                  await onCreateZone({ name, ...draftZone })
                  setDraftZone(null)
                }}
                onCancel={() => setDraftZone(null)}
              />
            </Popup>
          </>
        )}
        {suggestion?.tower && (
          <SuggestionLayer
            suggestion={suggestion}
            onAccept={onAcceptSuggestion}
            onDismiss={onDismissSuggestion}
          />
        )}
        <ScaleControl position="bottomleft" imperial={false} />
      </MapContainer>

      <div className="project-map__overlays">
        <aside className="project-map__legend" aria-label="Tower types">
          {TOWER_TYPES.map((type) => (
            <div key={type} className="project-map__legend-item">
              <span
                className="tower-dot"
                style={{ ['--tower-color' as string]: TOWER_STYLES[type].color }}
              />
              {TOWER_STYLES[type].label}
            </div>
          ))}
          {zones.length > 0 && (
            <div className="project-map__legend-item">
              <span className="zone-swatch" />
              No-build zone
            </div>
          )}
        </aside>
        <CoverageLegend
          visible={showCoverage}
          onToggle={setShowCoverage}
          summary={coverage?.summary ?? null}
        />
      </div>

      {recalculating && (
        <div className="project-map__recalculating" role="status">
          <span className="project-map__spinner" aria-hidden="true" />
          Recalculating coverage…
        </div>
      )}

      {drawingZone && (
        <div className="project-map__message" role="status">
          Drag a rectangle on the map to mark a no-build zone · Esc to cancel
        </div>
      )}

      {message && !drawingZone && (
        <div className="project-map__message" role="status">
          {message}
        </div>
      )}
    </div>
  )
}
