import { COVERAGE_COLORS, COVERAGE_LABELS } from './heatmap'
import type { CoverageSummary } from './types'
import './CoverageLegend.css'

interface CoverageLegendProps {
  visible: boolean
  onToggle: (visible: boolean) => void
  /** Thresholds come from the API summary; missing until the first result arrives. */
  summary: CoverageSummary | null
}

/** Show/hide switch for the heatmap and what its colours mean. */
export default function CoverageLegend({ visible, onToggle, summary }: CoverageLegendProps) {
  const strong = summary ? `≥ ${summary.strongThresholdDbm} dBm` : ''
  const weak = summary ? `≥ ${summary.weakThresholdDbm} dBm` : ''

  return (
    <section className="coverage-legend" aria-label="Coverage heatmap">
      <label className="coverage-legend__toggle">
        <input type="checkbox" checked={visible} onChange={(e) => onToggle(e.target.checked)} />
        Coverage heatmap
      </label>
      <ul className="coverage-legend__items" aria-hidden={!visible}>
        <LegendItem color={COVERAGE_COLORS.STRONG} label={COVERAGE_LABELS.STRONG} detail={strong} />
        <LegendItem color={COVERAGE_COLORS.WEAK} label={COVERAGE_LABELS.WEAK} detail={weak} />
        <LegendItem color={COVERAGE_COLORS.NONE} label={COVERAGE_LABELS.NONE} detail="dead zone" />
      </ul>
    </section>
  )
}

function LegendItem({ color, label, detail }: { color: string; label: string; detail: string }) {
  return (
    <li>
      <span className="coverage-legend__swatch" style={{ background: color }} />
      <span>{label}</span>
      {detail && <span className="coverage-legend__detail">{detail}</span>}
    </li>
  )
}
