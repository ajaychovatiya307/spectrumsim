import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError, type AxiosResponse } from 'axios'
import { afterEach, describe, expect, it, vi } from 'vitest'
import SuggestionCard from './SuggestionCard'
import type { Suggestion } from './types'

const SUGGESTION: Suggestion = {
  found: true,
  message: 'Covers 1959 cells that had no coverage before.',
  tower: {
    name: 'Suggested 4G LTE 1',
    latitude: 8.5,
    longitude: 76.940909,
    type: 'FOUR_G_LTE',
    frequencyMHz: 1800,
    transmitPowerDbm: 46,
    rangeKm: 5,
    cost: 2500000,
  },
  coverageBeforePercent: 0,
  coverageAfterPercent: 44.7,
  coverageGainPercent: 44.7,
  addedCost: 2500000,
  deadZone: { cellCount: 4386, areaKm2: 175.4, centerLatitude: 8.5, centerLongitude: 76.94 },
  candidatesEvaluated: 105,
  calculationTimeMs: 11,
}

describe('SuggestionCard', () => {
  afterEach(cleanup)

  it('shows the proposal: type, coverage before → after, gain, cost and target', () => {
    render(<SuggestionCard suggestion={SUGGESTION} onAccept={vi.fn()} onDismiss={vi.fn()} />)

    expect(screen.getByRole('heading').textContent).toBe('4G LTE')
    expect(screen.getByLabelText('Coverage before and after').textContent).toBe(
      '0.0%→44.7%+44.7 pts',
    )
    expect(screen.getByText('₹25,00,000')).toBeTruthy()
    expect(screen.getByText('5 km')).toBeTruthy()
    expect(screen.getByText('largest dead zone, ≈ 175.4 km²')).toBeTruthy()
  })

  it('accepts the proposal; while adding, it cannot be dismissed', async () => {
    const onAccept = vi.fn().mockResolvedValue(undefined)
    const onDismiss = vi.fn()
    render(<SuggestionCard suggestion={SUGGESTION} onAccept={onAccept} onDismiss={onDismiss} />)

    await userEvent.click(screen.getByRole('button', { name: 'Accept' }))

    expect(onAccept).toHaveBeenCalledTimes(1)
    // The page removes the card once the tower exists; until then a second action is blocked
    expect(screen.getByRole('button', { name: 'Dismiss' })).toHaveProperty('disabled', true)
  })

  it('dismisses the proposal', async () => {
    const onAccept = vi.fn()
    const onDismiss = vi.fn()
    render(<SuggestionCard suggestion={SUGGESTION} onAccept={onAccept} onDismiss={onDismiss} />)

    await userEvent.click(screen.getByRole('button', { name: 'Dismiss' }))

    expect(onDismiss).toHaveBeenCalledTimes(1)
    expect(onAccept).not.toHaveBeenCalled()
  })

  it('shows why accepting failed and lets the user try again', async () => {
    const onAccept = vi.fn().mockRejectedValue(
      new AxiosError('x', 'ERR_BAD_REQUEST', undefined, null, {
        status: 400,
        data: { status: 400, message: 'A project can have at most 500 towers' },
        headers: {},
      } as AxiosResponse),
    )
    render(<SuggestionCard suggestion={SUGGESTION} onAccept={onAccept} onDismiss={vi.fn()} />)

    await userEvent.click(screen.getByRole('button', { name: 'Accept' }))

    expect((await screen.findByRole('alert')).textContent).toBe(
      'A project can have at most 500 towers',
    )
    expect(screen.getByRole('button', { name: 'Accept' })).toBeTruthy()
  })
})
