import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError, type AxiosResponse } from 'axios'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { formatFrequency, formatInr, formatInrCompact, formatRange } from './format'
import NewTowerForm from './NewTowerForm'
import TowerDetails from './TowerDetails'
import type { Tower, TowerTypeInfo } from './types'

const TYPES: TowerTypeInfo[] = [
  {
    type: 'FIVE_G_MMWAVE',
    label: '5G mmWave',
    frequencyMHz: 28000,
    transmitPowerDbm: 30,
    rangeKm: 0.5,
    cost: 1500000,
  },
  {
    type: 'FIVE_G_MIDBAND',
    label: '5G Mid-band',
    frequencyMHz: 3500,
    transmitPowerDbm: 43,
    rangeKm: 2,
    cost: 3500000,
  },
  {
    type: 'FOUR_G_LTE',
    label: '4G LTE',
    frequencyMHz: 1800,
    transmitPowerDbm: 46,
    rangeKm: 5,
    cost: 2500000,
  },
]

const TOWER: Tower = {
  id: 9,
  projectId: 3,
  name: 'Pattom Macro',
  latitude: 8.523,
  longitude: 76.94,
  type: 'FIVE_G_MIDBAND',
  frequencyMHz: 3500,
  transmitPowerDbm: 43,
  rangeKm: 2,
  cost: 3500000,
  createdAt: '2026-11-01T10:00:00Z',
  updatedAt: '2026-11-01T10:00:00Z',
}

function apiError(status: number, message: string) {
  return new AxiosError('x', 'ERR_BAD_REQUEST', undefined, null, {
    status,
    data: { status, message },
    headers: {},
  } as AxiosResponse)
}

describe('NewTowerForm', () => {
  afterEach(cleanup)

  it('creates a mid-band tower by default at the clicked position', async () => {
    const onCreate = vi.fn().mockResolvedValue(undefined)
    render(
      <NewTowerForm
        position={{ lat: 8.5123456789, lng: 76.9123456789 }}
        towerTypes={TYPES}
        defaultName="Tower 4"
        onCreate={onCreate}
        onCancel={vi.fn()}
      />,
    )

    expect(screen.getByText('2 km · ₹35L')).toBeTruthy()
    await userEvent.click(screen.getByRole('button', { name: 'Add tower' }))

    expect(onCreate).toHaveBeenCalledWith({
      name: 'Tower 4',
      type: 'FIVE_G_MIDBAND',
      latitude: 8.512346,
      longitude: 76.912346,
    })
  })

  it('lets the user choose a name and type', async () => {
    const onCreate = vi.fn().mockResolvedValue(undefined)
    render(
      <NewTowerForm
        position={{ lat: 8.5, lng: 76.9 }}
        towerTypes={TYPES}
        defaultName="Tower 1"
        onCreate={onCreate}
        onCancel={vi.fn()}
      />,
    )

    await userEvent.clear(screen.getByRole('textbox'))
    await userEvent.type(screen.getByRole('textbox'), 'Beach small cell')
    await userEvent.click(screen.getByRole('radio', { name: /5G mmWave/ }))
    await userEvent.click(screen.getByRole('button', { name: 'Add tower' }))

    expect(onCreate).toHaveBeenCalledWith(
      expect.objectContaining({ name: 'Beach small cell', type: 'FIVE_G_MMWAVE' }),
    )
  })

  it('requires a name and shows server errors', async () => {
    const onCreate = vi
      .fn()
      .mockRejectedValue(apiError(400, 'A project can have at most 500 towers'))
    render(
      <NewTowerForm
        position={{ lat: 8.5, lng: 76.9 }}
        towerTypes={TYPES}
        defaultName=""
        onCreate={onCreate}
        onCancel={vi.fn()}
      />,
    )

    await userEvent.click(screen.getByRole('button', { name: 'Add tower' }))
    expect(screen.getByRole('alert').textContent).toBe('Name is required')
    expect(onCreate).not.toHaveBeenCalled()

    await userEvent.type(screen.getByRole('textbox'), 'One too many')
    await userEvent.click(screen.getByRole('button', { name: 'Add tower' }))
    expect((await screen.findByRole('alert')).textContent).toBe(
      'A project can have at most 500 towers',
    )
  })
})

describe('TowerDetails', () => {
  afterEach(cleanup)

  it('shows the tower values in readable units', () => {
    render(<TowerDetails tower={TOWER} onDelete={vi.fn()} />)

    expect(screen.getByText('5G Mid-band')).toBeTruthy()
    expect(screen.getByText('3.5 GHz')).toBeTruthy()
    expect(screen.getByText('43 dBm')).toBeTruthy()
    expect(screen.getByText('2 km')).toBeTruthy()
    expect(screen.getByText('₹35,00,000')).toBeTruthy()
  })

  it('deletes only after confirmation', async () => {
    const onDelete = vi.fn().mockResolvedValue(undefined)
    render(<TowerDetails tower={TOWER} onDelete={onDelete} />)

    await userEvent.click(screen.getByRole('button', { name: 'Delete tower' }))
    expect(onDelete).not.toHaveBeenCalled()
    expect(screen.getByText('Delete this tower?')).toBeTruthy()

    await userEvent.click(screen.getByRole('button', { name: 'Delete' }))
    expect(onDelete).toHaveBeenCalledWith(TOWER)
  })

  it('can cancel the delete', async () => {
    const onDelete = vi.fn()
    render(<TowerDetails tower={TOWER} onDelete={onDelete} />)

    await userEvent.click(screen.getByRole('button', { name: 'Delete tower' }))
    await userEvent.click(screen.getByRole('button', { name: 'Cancel' }))

    expect(screen.getByRole('button', { name: 'Delete tower' })).toBeTruthy()
    expect(onDelete).not.toHaveBeenCalled()
  })
})

describe('tower formatting', () => {
  it('formats money the Indian way and units for planners', () => {
    expect(formatInr(3500000)).toBe('₹35,00,000')
    expect(formatInrCompact(12500000)).toBe('₹1.3Cr')
    expect(formatRange(0.5)).toBe('500 m')
    expect(formatRange(5)).toBe('5 km')
    expect(formatFrequency(28000)).toBe('28 GHz')
    expect(formatFrequency(1800)).toBe('1.8 GHz')
    expect(formatFrequency(700)).toBe('700 MHz')
  })
})
