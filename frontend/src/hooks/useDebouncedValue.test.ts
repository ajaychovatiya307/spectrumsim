import { act, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useDebouncedValue } from './useDebouncedValue'

describe('useDebouncedValue', () => {
  beforeEach(() => vi.useFakeTimers())
  afterEach(() => vi.useRealTimers())

  it('returns the first value immediately', () => {
    const { result } = renderHook(() => useDebouncedValue(1, 500))

    expect(result.current).toBe(1)
  })

  it('updates only after the value stopped changing for the delay', () => {
    const { result, rerender } = renderHook(({ value }) => useDebouncedValue(value, 500), {
      initialProps: { value: 0 },
    })

    rerender({ value: 1 })
    act(() => vi.advanceTimersByTime(300))
    rerender({ value: 2 })
    act(() => vi.advanceTimersByTime(300))
    rerender({ value: 3 })
    act(() => vi.advanceTimersByTime(499))
    expect(result.current).toBe(0) // still waiting: every change restarted the timer

    act(() => vi.advanceTimersByTime(1))
    expect(result.current).toBe(3) // one update, with the latest value
  })
})
