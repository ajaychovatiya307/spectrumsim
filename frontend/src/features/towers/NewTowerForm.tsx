import { useState, type FormEvent } from 'react'
import { toApiError } from '../../api/apiError'
import Button from '../../components/Button/Button'
import { formatInrCompact, formatRange } from './format'
import { TOWER_STYLES } from './towerStyle'
import type { TowerRequest, TowerType, TowerTypeInfo } from './types'
import './towerPopup.css'

interface NewTowerFormProps {
  position: { lat: number; lng: number }
  towerTypes: TowerTypeInfo[]
  defaultName: string
  onCreate: (request: TowerRequest) => Promise<void>
  onCancel: () => void
}

/** Shown in a map popup where the user clicked: choose a name and a type, then add the tower. */
export default function NewTowerForm({
  position,
  towerTypes,
  defaultName,
  onCreate,
  onCancel,
}: NewTowerFormProps) {
  const [name, setName] = useState(defaultName)
  const [type, setType] = useState<TowerType>(towerTypes[1]?.type ?? towerTypes[0]?.type)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!name.trim()) {
      setError('Name is required')
      return
    }
    setSaving(true)
    setError(null)
    try {
      await onCreate({
        name: name.trim(),
        type,
        latitude: round6(position.lat),
        longitude: round6(position.lng),
      })
    } catch (err) {
      setError(toApiError(err).message)
      setSaving(false)
    }
  }

  return (
    <form className="tower-popup" onSubmit={handleSubmit} aria-label="New tower" noValidate>
      <h3 className="tower-popup__title">New tower</h3>
      <p className="tower-popup__coords">
        {position.lat.toFixed(5)}, {position.lng.toFixed(5)}
      </p>
      <label className="tower-popup__field">
        <span>Name</span>
        <input
          name="towerName"
          value={name}
          maxLength={100}
          autoFocus
          onChange={(e) => setName(e.target.value)}
        />
      </label>
      <fieldset className="tower-popup__types">
        <legend>Type</legend>
        {towerTypes.map((info) => (
          <label key={info.type} className="tower-popup__type">
            <input
              type="radio"
              name="towerType"
              value={info.type}
              checked={type === info.type}
              onChange={() => setType(info.type)}
            />
            <span
              className="tower-dot"
              style={{ ['--tower-color' as string]: TOWER_STYLES[info.type].color }}
            />
            <span className="tower-popup__type-label">{info.label}</span>
            <span className="tower-popup__type-meta">
              {formatRange(info.rangeKm)} · {formatInrCompact(info.cost)}
            </span>
          </label>
        ))}
      </fieldset>
      {error && (
        <p className="tower-popup__error" role="alert">
          {error}
        </p>
      )}
      <div className="tower-popup__actions">
        <Button variant="secondary" onClick={onCancel} disabled={saving}>
          Cancel
        </Button>
        <Button type="submit" loading={saving} loadingText="Adding…">
          Add tower
        </Button>
      </div>
    </form>
  )
}

/** 6 decimal places ≈ 11 cm: more precision than a map click has. */
function round6(value: number): number {
  return Math.round(value * 1e6) / 1e6
}
