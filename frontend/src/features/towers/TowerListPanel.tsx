import { useEffect, useRef } from 'react'
import { pluralize } from '../projects/format'
import { formatInr, formatInrCompact } from './format'
import { TOWER_STYLES } from './towerStyle'
import type { Tower } from './types'
import './TowerListPanel.css'

interface TowerListPanelProps {
  towers: Tower[]
  selectedTowerId: number | null
  onSelect: (tower: Tower) => void
}

/** Clickable list of the project's towers (the plan summary above it comes from the coverage API). */
export default function TowerListPanel({ towers, selectedTowerId, onSelect }: TowerListPanelProps) {
  const listRef = useRef<HTMLUListElement>(null)

  // When a tower is selected on the map, bring its row into view
  useEffect(() => {
    if (selectedTowerId === null) return
    const row = listRef.current?.querySelector<HTMLElement>(`[data-tower-id="${selectedTowerId}"]`)
    // scrollIntoView is missing in some test DOMs
    row?.scrollIntoView?.({ block: 'nearest', behavior: 'smooth' })
  }, [selectedTowerId])

  return (
    <section className="tower-panel" aria-label="Towers in this project">
      {towers.length === 0 ? (
        <p className="tower-panel__empty">
          No towers yet. Click inside the dashed area on the map to add your first tower.
        </p>
      ) : (
        <ul ref={listRef} className="tower-panel__list">
          {towers.map((tower) => {
            const style = TOWER_STYLES[tower.type]
            const selected = tower.id === selectedTowerId
            return (
              <li key={tower.id}>
                <button
                  type="button"
                  data-tower-id={tower.id}
                  className={`tower-panel__item${selected ? ' tower-panel__item--selected' : ''}`}
                  aria-current={selected ? 'true' : undefined}
                  onClick={() => onSelect(tower)}
                >
                  <span
                    className="tower-dot"
                    style={{ ['--tower-color' as string]: style.color }}
                  />
                  <span className="tower-panel__item-text">
                    <span className="tower-panel__item-name">{tower.name}</span>
                    <span className="tower-panel__item-type">{style.label}</span>
                  </span>
                  <span className="tower-panel__item-cost" title={formatInr(tower.cost)}>
                    {formatInrCompact(tower.cost)}
                  </span>
                </button>
              </li>
            )
          })}
        </ul>
      )}
      <p className="tower-panel__footer">
        {pluralize(towers.length, 'tower')} · click one to find it
      </p>
    </section>
  )
}
