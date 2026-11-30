import { areaSizeKm } from '../projects/format'
import type { Project } from '../projects/types'
import { formatInr } from '../towers/format'
import { TOWER_STYLES, TOWER_TYPES } from '../towers/towerStyle'
import { COVERAGE_COLORS } from './heatmap'
import type { Coverage } from './types'
import './CoverageSummaryPanel.css'

interface CoverageSummaryPanelProps {
  project: Project
  coverage: Coverage | null
  loading: boolean
  error: string | null
}

const numberFormat = new Intl.NumberFormat('en-IN')

/**
 * Plan at a glance, straight from the coverage API: coverage %, dead zones, total cost and towers per type.
 * While a new result loads, the previous numbers stay visible (marked as updating).
 */
export default function CoverageSummaryPanel({
  project,
  coverage,
  loading,
  error,
}: CoverageSummaryPanelProps) {
  if (!coverage) {
    return (
      <section className="coverage-summary" aria-label="Coverage summary" aria-busy={loading}>
        {error ? (
          <p className="coverage-summary__error" role="alert">
            Coverage could not be calculated: {error}
          </p>
        ) : (
          <p className="coverage-summary__placeholder">Calculating coverage…</p>
        )}
      </section>
    )
  }

  const summary = coverage.summary
  const { widthKm, heightKm } = areaSizeKm(project)
  const deadZoneKm2 = (summary.deadZoneCells / summary.totalCells) * widthKm * heightKm
  const weakPercent = Math.max(0, summary.coveragePercent - summary.strongCoveragePercent)

  return (
    <section className="coverage-summary" aria-label="Coverage summary" aria-busy={loading}>
      <div className="coverage-summary__headline">
        <span className="coverage-summary__label">Coverage</span>
        {loading && <span className="coverage-summary__updating">Updating…</span>}
      </div>
      <p className="coverage-summary__percent">{summary.coveragePercent.toFixed(1)}%</p>
      <div
        className="coverage-summary__bar"
        role="img"
        aria-label={`${summary.strongCoveragePercent.toFixed(1)}% strong, ${weakPercent.toFixed(1)}% weak`}
      >
        <span
          style={{ width: `${summary.strongCoveragePercent}%`, background: COVERAGE_COLORS.STRONG }}
        />
        <span style={{ width: `${weakPercent}%`, background: COVERAGE_COLORS.WEAK }} />
      </div>

      <dl className="coverage-summary__facts">
        <div>
          <dt>Strong signal</dt>
          <dd>{summary.strongCoveragePercent.toFixed(1)}%</dd>
        </div>
        <div>
          <dt>Dead zones</dt>
          <dd>
            {numberFormat.format(summary.deadZoneCells)} cells
            <span className="coverage-summary__sub">≈ {deadZoneKm2.toFixed(1)} km²</span>
          </dd>
        </div>
        <div className="coverage-summary__wide">
          <dt>Total cost</dt>
          <dd>{formatInr(summary.totalCost)}</dd>
        </div>
      </dl>

      <ul className="coverage-summary__types" aria-label="Towers per type">
        {TOWER_TYPES.map((type) => (
          <li key={type}>
            <span
              className="tower-dot"
              style={{ ['--tower-color' as string]: TOWER_STYLES[type].color }}
            />
            {TOWER_STYLES[type].label}
            <strong>{summary.towersByType[type] ?? 0}</strong>
          </li>
        ))}
      </ul>

      {error && (
        <p className="coverage-summary__error" role="alert">
          Showing the last result: {error}
        </p>
      )}
    </section>
  )
}
