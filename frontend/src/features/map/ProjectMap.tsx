import type { LatLngBoundsExpression } from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { MapContainer, Marker, Rectangle, ScaleControl, TileLayer, Tooltip } from 'react-leaflet'
import type { Project } from '../projects/types'
import { TOWER_STYLES, TOWER_TYPES, towerIcon } from '../towers/towerStyle'
import type { Tower } from '../towers/types'
import { TILE_LAYER } from './mapConfig'
import './ProjectMap.css'

interface ProjectMapProps {
  project: Project
  towers: Tower[]
}

/** Map of one project: the project area as a dashed rectangle and a marker per tower. */
export default function ProjectMap({ project, towers }: ProjectMapProps) {
  const bounds: LatLngBoundsExpression = [
    [project.minLat, project.minLng],
    [project.maxLat, project.maxLng],
  ]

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
        {towers.map((tower) => (
          <Marker
            key={tower.id}
            position={[tower.latitude, tower.longitude]}
            icon={towerIcon(tower.type)}
            title={tower.name}
          >
            <Tooltip direction="top" offset={[0, -16]}>
              {tower.name}
            </Tooltip>
          </Marker>
        ))}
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
    </div>
  )
}
