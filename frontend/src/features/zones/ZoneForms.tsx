import { useState, type FormEvent } from 'react'
import { toApiError } from '../../api/apiError'
import Button from '../../components/Button/Button'
import type { NoBuildZone } from './types'
import './zones.css'

/** Popup content after drawing a rectangle: name the zone, then save or cancel. */
export function NewZoneForm({
  defaultName,
  onSave,
  onCancel,
}: {
  defaultName: string
  onSave: (name: string) => Promise<void>
  onCancel: () => void
}) {
  const [name, setName] = useState(defaultName)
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
      await onSave(name.trim())
    } catch (err) {
      // e.g. "1 tower(s) stand inside this no-build zone. Move or delete them first."
      setError(toApiError(err).message)
      setSaving(false)
    }
  }

  return (
    <form className="zone-popup" onSubmit={handleSubmit} aria-label="New no-build zone" noValidate>
      <h3 className="zone-popup__title">New no-build zone</h3>
      <p className="zone-popup__hint">No tower can be placed or suggested inside it.</p>
      <label className="zone-popup__field">
        <span>Name</span>
        <input
          name="zoneName"
          value={name}
          maxLength={100}
          autoFocus
          onChange={(e) => setName(e.target.value)}
        />
      </label>
      {error && (
        <p className="zone-popup__error" role="alert">
          {error}
        </p>
      )}
      <div className="zone-popup__actions">
        <Button variant="secondary" onClick={onCancel} disabled={saving}>
          Cancel
        </Button>
        <Button type="submit" loading={saving} loadingText="Saving…">
          Save zone
        </Button>
      </div>
    </form>
  )
}

/** Popup content of an existing zone: rename or delete it. */
export function ZoneDetails({
  zone,
  onRename,
  onDelete,
}: {
  zone: NoBuildZone
  onRename: (zone: NoBuildZone, name: string) => Promise<void>
  onDelete: (zone: NoBuildZone) => Promise<void>
}) {
  const [mode, setMode] = useState<'view' | 'rename' | 'confirm-delete'>('view')
  const [name, setName] = useState(zone.name)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function run(action: () => Promise<void>) {
    setBusy(true)
    setError(null)
    try {
      await action()
      setMode('view')
    } catch (err) {
      setError(toApiError(err).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="zone-popup">
      <p className="zone-popup__eyebrow">No-build zone</p>
      {mode === 'rename' ? (
        <form
          className="zone-popup__rename"
          onSubmit={(e) => {
            e.preventDefault()
            if (!name.trim()) {
              setError('Name is required')
              return
            }
            void run(() => onRename(zone, name.trim()))
          }}
          noValidate
        >
          <label className="zone-popup__field">
            <span>Name</span>
            <input
              name="zoneName"
              value={name}
              maxLength={100}
              autoFocus
              onChange={(e) => setName(e.target.value)}
            />
          </label>
          <div className="zone-popup__actions">
            <Button variant="secondary" onClick={() => setMode('view')} disabled={busy}>
              Cancel
            </Button>
            <Button type="submit" loading={busy} loadingText="Saving…">
              Save
            </Button>
          </div>
        </form>
      ) : (
        <h3 className="zone-popup__title">{zone.name}</h3>
      )}
      <p className="zone-popup__hint">Towers cannot be placed or suggested here.</p>
      {error && (
        <p className="zone-popup__error" role="alert">
          {error}
        </p>
      )}
      {mode === 'view' && (
        <div className="zone-popup__actions">
          <Button variant="secondary" onClick={() => setMode('rename')}>
            Rename
          </Button>
          <Button
            variant="secondary"
            className="button--danger-outline"
            onClick={() => setMode('confirm-delete')}
          >
            Delete zone
          </Button>
        </div>
      )}
      {mode === 'confirm-delete' && (
        <div className="zone-popup__confirm">
          <span>Delete this zone?</span>
          <div className="zone-popup__actions">
            <Button variant="secondary" onClick={() => setMode('view')} disabled={busy}>
              Cancel
            </Button>
            <Button
              className="button--danger"
              onClick={() => void run(() => onDelete(zone))}
              loading={busy}
              loadingText="Deleting…"
            >
              Delete
            </Button>
          </div>
        </div>
      )}
    </div>
  )
}
