import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { toApiError } from '../api/apiError'
import Alert from '../components/Alert/Alert'
import { planMetrics, winner, type Better, type PlanMetrics } from '../features/compare/metrics'
import type { CoverageState } from '../features/coverage/useCoverage'
import { useCoverage } from '../features/coverage/useCoverage'
import { fetchProjects } from '../features/projects/projectsApi'
import type { Project } from '../features/projects/types'
import { formatInr } from '../features/towers/format'
import { TOWER_STYLES, TOWER_TYPES } from '../features/towers/towerStyle'
import './ComparePage.css'

/** The dropdowns list up to this many projects (the API's page size limit). */
const MAX_PROJECTS = 100

interface MetricRow {
  label: string
  better: Better
  value: (m: PlanMetrics) => number | null
  format: (value: number) => string
  tolerance?: number
}

const percent = (value: number) => `${value.toFixed(1)}%`
const km2 = (value: number) => `${value.toFixed(1)} km²`

/** Rows of the comparison; "better" says which direction wins. */
const ROWS: MetricRow[] = [
  {
    label: 'Coverage',
    better: 'higher',
    value: (m) => m.coveragePercent,
    format: percent,
    tolerance: 0.05,
  },
  {
    label: 'Strong signal',
    better: 'higher',
    value: (m) => m.strongCoveragePercent,
    format: percent,
    tolerance: 0.05,
  },
  {
    label: 'Covered area',
    better: 'higher',
    value: (m) => m.coveredKm2,
    format: km2,
    tolerance: 0.05,
  },
  {
    label: 'Dead zones',
    better: 'lower',
    value: (m) => m.deadZoneKm2,
    format: km2,
    tolerance: 0.05,
  },
  {
    label: 'Total cost',
    better: 'lower',
    value: (m) => m.totalCost,
    format: formatInr,
    tolerance: 0.5,
  },
  {
    label: 'Cost per covered km²',
    better: 'lower',
    value: (m) => m.costPerCoveredKm2,
    format: formatInr,
    tolerance: 0.5,
  },
  { label: 'Towers', better: 'lower', value: (m) => m.towerCount, format: String },
]

function parseId(value: string | null): number | null {
  const id = Number(value)
  return Number.isInteger(id) && id > 0 ? id : null
}

/**
 * Side-by-side comparison of two plans (projects). The selection is kept in the URL (?a=1&b=2), so a
 * comparison can be bookmarked and the "Duplicate as new plan" button can open it directly.
 */
export default function ComparePage() {
  const [params, setParams] = useSearchParams()
  const idA = parseId(params.get('a'))
  const idB = parseId(params.get('b'))

  const [projects, setProjects] = useState<Project[] | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const coverageA = useCoverage(idA)
  const coverageB = useCoverage(idB)

  useEffect(() => {
    fetchProjects(0, MAX_PROJECTS)
      .then((page) => setProjects([...page.content].sort((x, y) => x.name.localeCompare(y.name))))
      .catch((error: unknown) => setLoadError(toApiError(error).message))
  }, [])

  const projectA = projects?.find((p) => p.id === idA) ?? null
  const projectB = projects?.find((p) => p.id === idB) ?? null

  function select(side: 'a' | 'b', value: string) {
    const next = new URLSearchParams(params)
    if (value) next.set(side, value)
    else next.delete(side)
    setParams(next, { replace: true })
  }

  const metricsA = metricsOf(projectA, coverageA)
  const metricsB = metricsOf(projectB, coverageB)

  return (
    <main className="page page--scroll">
      <div className="compare">
        <header className="compare__header">
          <h1>Compare plans</h1>
          <p>Pick two projects to see which plan covers more for the money.</p>
        </header>

        {loadError && <Alert>{loadError}</Alert>}

        <div className="compare__pickers">
          <PlanPicker
            label="Plan A"
            projects={projects}
            selectedId={idA}
            otherId={idB}
            onChange={(v) => select('a', v)}
          />
          <PlanPicker
            label="Plan B"
            projects={projects}
            selectedId={idB}
            otherId={idA}
            onChange={(v) => select('b', v)}
          />
        </div>

        {projects && projects.length < 2 && (
          <Alert variant="info">
            You need at least two projects. Open a project and use “Duplicate as new plan” to create
            an alternative.
          </Alert>
        )}

        {(projectA || projectB) && (
          <table className="compare__table">
            <thead>
              <tr>
                <th scope="col">Metric</th>
                <PlanHeading project={projectA} coverage={coverageA} />
                <PlanHeading project={projectB} coverage={coverageB} />
              </tr>
            </thead>
            <tbody>
              {ROWS.map((row) => {
                const a = metricsA ? row.value(metricsA) : null
                const b = metricsB ? row.value(metricsB) : null
                const best = winner(a, b, row.better, row.tolerance)
                return (
                  <tr key={row.label}>
                    <th scope="row">
                      {row.label}
                      <span className="compare__direction">
                        {row.better === 'higher' ? 'higher is better' : 'lower is better'}
                      </span>
                    </th>
                    <ValueCell value={a} format={row.format} best={best === 'a'} />
                    <ValueCell value={b} format={row.format} best={best === 'b'} />
                  </tr>
                )
              })}
              <tr>
                <th scope="row">Towers per type</th>
                <TypesCell coverage={coverageA} />
                <TypesCell coverage={coverageB} />
              </tr>
            </tbody>
          </table>
        )}
      </div>
    </main>
  )
}

function metricsOf(project: Project | null, coverage: CoverageState): PlanMetrics | null {
  return project && coverage.data ? planMetrics(project, coverage.data.summary) : null
}

function PlanPicker({
  label,
  projects,
  selectedId,
  otherId,
  onChange,
}: {
  label: string
  projects: Project[] | null
  selectedId: number | null
  otherId: number | null
  onChange: (value: string) => void
}) {
  return (
    <label className="compare__picker">
      <span>{label}</span>
      <select
        value={selectedId ?? ''}
        onChange={(e) => onChange(e.target.value)}
        disabled={!projects}
      >
        <option value="">{projects ? 'Choose a project…' : 'Loading projects…'}</option>
        {projects?.map((p) => (
          <option key={p.id} value={p.id} disabled={p.id === otherId}>
            {p.name}
          </option>
        ))}
      </select>
    </label>
  )
}

function PlanHeading({ project, coverage }: { project: Project | null; coverage: CoverageState }) {
  return (
    <th scope="col" className="compare__plan">
      {project ? (
        <>
          <Link to={`/projects/${project.id}`}>{project.name}</Link>
          {coverage.loading && <span className="compare__status">Calculating…</span>}
          {coverage.error && (
            <span className="compare__status compare__status--error">{coverage.error}</span>
          )}
        </>
      ) : (
        <span className="compare__status">Not selected</span>
      )}
    </th>
  )
}

function ValueCell({
  value,
  format,
  best,
}: {
  value: number | null
  format: (value: number) => string
  best: boolean
}) {
  return (
    <td className={best ? 'compare__value compare__value--best' : 'compare__value'}>
      {value === null ? '–' : format(value)}
      {best && <span className="compare__badge">better</span>}
    </td>
  )
}

function TypesCell({ coverage }: { coverage: CoverageState }) {
  const byType = coverage.data?.summary.towersByType
  return (
    <td className="compare__value">
      {byType
        ? TOWER_TYPES.map((type) => (
            <span key={type} className="compare__type">
              <span
                className="tower-dot"
                style={{ ['--tower-color' as string]: TOWER_STYLES[type].color }}
              />
              {TOWER_STYLES[type].label} {byType[type]}
            </span>
          ))
        : '–'}
    </td>
  )
}
