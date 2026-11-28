import { useApiStatus, type ApiStatus } from './useApiStatus'
import './ApiStatusIndicator.css'

const LABELS: Record<ApiStatus, string> = {
  checking: 'Checking…',
  up: 'UP',
  down: 'DOWN',
}

/** Small "API: UP / DOWN" badge with a coloured dot. */
export default function ApiStatusIndicator() {
  const { status, lastChecked } = useApiStatus()
  const tooltip = lastChecked
    ? `Last checked ${lastChecked.toLocaleTimeString()}`
    : 'Checking API status'

  return (
    // role="status" + aria-live: screen readers announce changes without stealing focus
    <div
      className={`api-status api-status--${status}`}
      role="status"
      aria-live="polite"
      title={tooltip}
    >
      <span className="api-status__dot" aria-hidden="true" />
      <span>
        API: <strong>{LABELS[status]}</strong>
      </span>
    </div>
  )
}
