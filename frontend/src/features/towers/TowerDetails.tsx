import { useState } from 'react'
import { toApiError } from '../../api/apiError'
import Button from '../../components/Button/Button'
import { formatFrequency, formatInr, formatRange } from './format'
import { TOWER_STYLES } from './towerStyle'
import type { Tower } from './types'
import './towerPopup.css'

interface TowerDetailsProps {
  tower: Tower
  onDelete: (tower: Tower) => Promise<void>
}

/** Shown in a tower marker's popup: the tower's values and a delete button with confirmation. */
export default function TowerDetails({ tower, onDelete }: TowerDetailsProps) {
  const [confirming, setConfirming] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const style = TOWER_STYLES[tower.type]

  async function handleDelete() {
    setDeleting(true)
    setError(null)
    try {
      await onDelete(tower)
    } catch (err) {
      setError(toApiError(err).message)
      setDeleting(false)
    }
  }

  return (
    <div className="tower-popup">
      <h3 className="tower-popup__title">{tower.name}</h3>
      <p className="tower-popup__type-badge">
        <span className="tower-dot" style={{ ['--tower-color' as string]: style.color }} />
        {style.label}
      </p>
      <dl className="tower-popup__facts">
        <dt>Frequency</dt>
        <dd>{formatFrequency(tower.frequencyMHz)}</dd>
        <dt>Power</dt>
        <dd>{tower.transmitPowerDbm} dBm</dd>
        <dt>Range</dt>
        <dd>{formatRange(tower.rangeKm)}</dd>
        <dt>Cost</dt>
        <dd>{formatInr(tower.cost)}</dd>
        <dt>Position</dt>
        <dd>
          {tower.latitude.toFixed(5)}, {tower.longitude.toFixed(5)}
        </dd>
      </dl>
      <p className="tower-popup__hint">Drag the marker to move this tower.</p>
      {error && (
        <p className="tower-popup__error" role="alert">
          {error}
        </p>
      )}
      {confirming ? (
        <div className="tower-popup__confirm">
          <span>Delete this tower?</span>
          <div className="tower-popup__actions">
            <Button variant="secondary" onClick={() => setConfirming(false)} disabled={deleting}>
              Cancel
            </Button>
            <Button
              className="button--danger"
              onClick={handleDelete}
              loading={deleting}
              loadingText="Deleting…"
            >
              Delete
            </Button>
          </div>
        </div>
      ) : (
        <div className="tower-popup__actions">
          <Button
            variant="secondary"
            className="button--danger-outline"
            onClick={() => setConfirming(true)}
          >
            Delete tower
          </Button>
        </div>
      )}
    </div>
  )
}
