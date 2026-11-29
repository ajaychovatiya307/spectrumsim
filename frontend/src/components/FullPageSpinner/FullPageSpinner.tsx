import './FullPageSpinner.css'

/** Shown while something blocks the whole page, e.g. restoring the session at startup. */
export default function FullPageSpinner({ label = 'Loading…' }: { label?: string }) {
  return (
    <div className="full-page-spinner" role="status" aria-live="polite">
      <span className="full-page-spinner__circle" aria-hidden="true" />
      <span>{label}</span>
    </div>
  )
}
