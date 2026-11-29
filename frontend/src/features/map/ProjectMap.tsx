import type { LatLngBoundsExpression, LeafletMouseEvent, Marker as LeafletMarker } from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { useEffect, useState } from 'react'
import {
  MapContainer,
  Marker,
  Popup,
  Rectangle,
  ScaleControl,
  TileLayer,
  Tooltip,
  useMapEvents,
} from 'react-leaflet'
import { toApiError } from '../../api/apiError'
import type { Project } from '../projects/types'
import NewTowerForm from '../towers/NewTowerForm'
import TowerDetails from '../towers/TowerDetails'
import { TOWER_STYLES, TOWER_TYPES, towerIcon } from '../towers/towerStyle'
import type { Tower, TowerRequest, TowerTypeInfo } from '../towers/types'
import { TILE_LAYER } from './mapConfig'
import './ProjectMap.css'

interface ProjectMapProps {
  project: Project
  towers: Tower[]
  towerTypes: TowerTypeInfo[]
  onCreateTower: (request: TowerRequest) => Promise<void>
  onMoveTower: (tower: Tower, latitude: number, longitude: number) => Promise<void>
  onDeleteTower: (tower: Tower) => Promise<void>
}

const MESSAGE_DURATION_MS = 4000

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

/**
 * Interactive map of one project:
 * - click inside the dashed area → popup to add a tower,
 * - drag a marker → move the tower (snaps back if the move is not allowed),
 * - click a marker → details and delete.
 */
export default function ProjectMap({
  project,
  towers,
  towerTypes,
  onCreateTower,
  onMoveTower,
  onDeleteTower,
}: ProjectMapProps) {
  const [draft, setDraft] = useState<{ lat: number; lng: number } | null>(null)
  const [message, setMessage] = useState<string | null>(null)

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
    const { lat, lng } = event.latlng
    if (!isInside(project, lat, lng)) {
      setDraft(null)
      setMessage('Click inside the dashed project area to add a tower.')
      return
    }
    setMessage(null)
    setDraft({ lat, lng })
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
        <MapClickHandler onClick={handleMapClick} />

        {towers.map((tower) => (
          <Marker
            key={tower.id}
            position={[tower.latitude, tower.longitude]}
            icon={towerIcon(tower.type)}
            title={tower.name}
            draggable
            // Pan the map when a marker is dragged to the edge
            autoPan
            eventHandlers={{
              dragend: (event) => handleDragEnd(tower, event.target as LeafletMarker),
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
        <ScaleControl position="bottomleft" imperial={false} />
      </MapContainer>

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
      </aside>

      {message && (
        <div className="project-map__message" role="status">
          {message}
        </div>
      )}
    </div>
  )
}
