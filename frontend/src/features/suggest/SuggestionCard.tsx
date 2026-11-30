import { useState } from 'react'
import { toApiError } from '../../api/apiError'
import Button from '../../components/Button/Button'
import { formatInr, formatRange } from '../towers/format'
import { TOWER_STYLES } from '../towers/towerStyle'
import type { Suggestion } from './types'
import './SuggestionCard.css'

interface SuggestionCardProps {
  suggestion: Suggestion
  onAccept: () => Promise<void>
  onDismiss: () => void
}

/** Content of the suggestion popup: what is proposed, what it gains, what it costs, and Accept / Dismiss. */
export default function SuggestionCard({ suggestion, onAccept, onDismiss }: SuggestionCardProps) {
  const [accepting, setAccepting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const tower = suggestion.tower
  if (!tower) return null
  const style = TOWER_STYLES[tower.type]

  async function handleAccept() {
    setAccepting(true)
    setError(null)
    try {
      await onAccept()
    } catch (err) {
      setError(toApiError(err).message)
      setAccepting(false)
    }
  }

  return (
    <div className="suggestion-card">
      <p className="suggestion-card__eyebrow">Suggested tower</p>
      <h3 className="suggestion-card__title">
        <span className="tower-dot" style={{ ['--tower-color' as string]: style.color }} />
        {style.label}
      </h3>

      <div className="suggestion-card__coverage" aria-label="Coverage before and after">
        <span>{suggestion.coverageBeforePercent.toFixed(1)}%</span>
        <span aria-hidden="true">→</span>
        <strong>{suggestion.coverageAfterPercent.toFixed(1)}%</strong>
        <span className="suggestion-card__gain">
          +{suggestion.coverageGainPercent.toFixed(1)} pts
        </span>
      </div>

      <dl className="suggestion-card__facts">
        <dt>Added cost</dt>
        <dd>{formatInr(suggestion.addedCost)}</dd>
        <dt>Range</dt>
        <dd>{tower.rangeKm !== undefined ? formatRange(tower.rangeKm) : '–'}</dd>
        {suggestion.deadZone && (
          <>
            <dt>Targets</dt>
            <dd>largest dead zone, ≈ {suggestion.deadZone.areaKm2.toFixed(1)} km²</dd>
          </>
        )}
      </dl>
      <p className="suggestion-card__hint">{suggestion.message}</p>

      {error && (
        <p className="suggestion-card__error" role="alert">
          {error}
        </p>
      )}
      <div className="suggestion-card__actions">
        <Button variant="secondary" onClick={onDismiss} disabled={accepting}>
          Dismiss
        </Button>
        <Button onClick={handleAccept} loading={accepting} loadingText="Adding…">
          Accept
        </Button>
      </div>
    </div>
  )
}
