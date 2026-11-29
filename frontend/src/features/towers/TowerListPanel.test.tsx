import { cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import TowerListPanel from './TowerListPanel'
import type { Tower, TowerType } from './types'

function tower(id: number, type: TowerType, cost: number): Tower {
  return {
    id,
    projectId: 1,
    name: `Tower ${id}`,
    latitude: 8.5,
    longitude: 76.9,
    type,
    frequencyMHz: 3500,
    transmitPowerDbm: 43,
    rangeKm: 2,
    cost,
    createdAt: '2026-11-01T10:00:00Z',
    updatedAt: '2026-11-01T10:00:00Z',
  }
}

const TOWERS = [
  tower(1, 'FIVE_G_MIDBAND', 3500000),
  tower(2, 'FIVE_G_MIDBAND', 3500000),
  tower(3, 'FIVE_G_MMWAVE', 1500000),
  tower(4, 'FOUR_G_LTE', 2500000),
]

describe('TowerListPanel', () => {
  afterEach(cleanup)

  it('summarises the plan: count, total cost and towers per type', () => {
    render(<TowerListPanel towers={TOWERS} selectedTowerId={null} onSelect={vi.fn()} />)

    expect(screen.getByText('₹1,10,00,000')).toBeTruthy() // 35 + 35 + 15 + 25 lakh
    const perType = within(screen.getByRole('list', { name: 'Towers per type' }))
    expect(perType.getByText('5G Mid-band').parentElement!.textContent).toContain('2')
    expect(perType.getByText('5G mmWave').parentElement!.textContent).toContain('1')
    expect(perType.getByText('4G LTE').parentElement!.textContent).toContain('1')
  })

  it('lists every tower with its type and cost, and reports clicks', async () => {
    const onSelect = vi.fn()
    render(<TowerListPanel towers={TOWERS} selectedTowerId={null} onSelect={onSelect} />)

    const row = screen.getByRole('button', { name: /Tower 3/ })
    expect(row.textContent).toContain('5G mmWave')
    expect(row.textContent).toContain('₹15L')

    await userEvent.click(row)
    expect(onSelect).toHaveBeenCalledWith(TOWERS[2])
  })

  it('highlights the selected tower', () => {
    render(<TowerListPanel towers={TOWERS} selectedTowerId={4} onSelect={vi.fn()} />)

    expect(screen.getByRole('button', { name: /Tower 4/ }).getAttribute('aria-current')).toBe(
      'true',
    )
    expect(screen.getByRole('button', { name: /Tower 1/ }).getAttribute('aria-current')).toBeNull()
  })

  it('explains how to add the first tower when there are none', () => {
    render(<TowerListPanel towers={[]} selectedTowerId={null} onSelect={vi.fn()} />)

    expect(screen.getByText(/No towers yet/)).toBeTruthy()
    expect(screen.getByText('₹0')).toBeTruthy()
  })
})
