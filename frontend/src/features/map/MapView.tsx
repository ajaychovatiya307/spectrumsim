import { MapContainer, ScaleControl, TileLayer } from 'react-leaflet'
import 'leaflet/dist/leaflet.css'
import { DEFAULT_ZOOM, TILE_LAYER, TRIVANDRUM_CENTER } from './mapConfig'
import './MapView.css'

/** Interactive base map that fills its parent element. Towers and coverage layers are added later. */
export default function MapView() {
  return (
    <MapContainer
      center={TRIVANDRUM_CENTER}
      zoom={DEFAULT_ZOOM}
      scrollWheelZoom
      className="map-view"
    >
      <TileLayer
        url={TILE_LAYER.url}
        attribution={TILE_LAYER.attribution}
        maxZoom={TILE_LAYER.maxZoom}
      />
      {/* Metric scale bar: planners reason in metres and kilometres */}
      <ScaleControl position="bottomleft" imperial={false} />
    </MapContainer>
  )
}
