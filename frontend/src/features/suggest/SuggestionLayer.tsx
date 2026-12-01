import L, { type Marker as LeafletMarker } from 'leaflet'
import { useEffect, useMemo, useRef } from 'react'
import { Circle, Marker, Popup, useMap } from 'react-leaflet'
import { TOWER_STYLES } from '../towers/towerStyle'
import SuggestionCard from './SuggestionCard'
import type { Suggestion } from './types'

interface SuggestionLayerProps {
  suggestion: Suggestion
  onAccept: () => Promise<void>
  onDismiss: () => void
}

/**
 * Preview of a suggested tower on the map: a dashed marker, a dashed circle showing its range, and a popup
 * with Accept / Dismiss. The map pans to it and opens the popup when a new suggestion arrives.
 */
export default function SuggestionLayer({ suggestion, onAccept, onDismiss }: SuggestionLayerProps) {
  const map = useMap()
  const markerRef = useRef<LeafletMarker>(null)
  const tower = suggestion.tower!
  const style = TOWER_STYLES[tower.type]
  const position: [number, number] = [tower.latitude, tower.longitude]

  const icon = useMemo(
    () =>
      L.divIcon({
        className: 'tower-marker-wrapper',
        html: `<span class="tower-marker tower-marker--suggested" style="--tower-color:${style.color}">${style.badge}</span>`,
        iconSize: [32, 32],
        iconAnchor: [16, 16],
        popupAnchor: [0, -16],
      }),
    [style],
  )

  // Bring the suggestion into view and open its popup once the pan has finished
  useEffect(() => {
    map.panTo(position)
    map.once('moveend', () => markerRef.current?.openPopup())
    // Only a new suggestion should move the map
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [suggestion, map])

  return (
    <>
      {tower.rangeKm !== undefined && (
        <Circle
          center={position}
          radius={tower.rangeKm * 1000}
          pathOptions={{ color: style.color, weight: 2, dashArray: '6 6', fillOpacity: 0.08 }}
          interactive={false}
        />
      )}
      <Marker
        ref={markerRef}
        position={position}
        icon={icon}
        title={tower.name}
        zIndexOffset={1000}
      >
        <Popup minWidth={260} autoPan>
          <SuggestionCard suggestion={suggestion} onAccept={onAccept} onDismiss={onDismiss} />
        </Popup>
      </Marker>
    </>
  )
}
