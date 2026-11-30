import { renderHook, waitFor } from '@testing-library/react'
import { AxiosError, type AxiosResponse } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as coverageApi from './coverageApi'
import type { Coverage } from './types'
import { useCoverage } from './useCoverage'

vi.mock('./coverageApi')
const api = vi.mocked(coverageApi)

function coverage(percent: number): Coverage {
  return {
    projectId: 7,
    summary: {
      towerCount: 1,
      towersByType: { FIVE_G_MMWAVE: 0, FIVE_G_MIDBAND: 1, FOUR_G_LTE: 0 },
      totalCost: 3500000,
      totalCells: 4,
      strongCells: 1,
      weakCells: 1,
      deadZoneCells: 2,
      coveragePercent: percent,
      strongCoveragePercent: 25,
      rows: 2,
      columns: 2,
      cellSizeMeters: 200,
      calculationTimeMs: 1,
      calculatedAt: '2026-12-01T10:00:00Z',
      strongThresholdDbm: -85,
      weakThresholdDbm: -100,
    },
    cells: [],
  }
}

/** A promise the test resolves by hand, to control when "the server" answers. */
function deferred<T>() {
  let resolve!: (value: T) => void
  let reject!: (reason: unknown) => void
  const promise = new Promise<T>((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

describe('useCoverage', () => {
  beforeEach(() => vi.resetAllMocks())

  it('loads the coverage of the project', async () => {
    api.fetchCoverage.mockResolvedValue(coverage(50))

    const { result } = renderHook(() => useCoverage(7))

    expect(result.current.loading).toBe(true)
    expect(result.current.data).toBeNull()
    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.data?.summary.coveragePercent).toBe(50)
    expect(result.current.error).toBeNull()
    expect(api.fetchCoverage).toHaveBeenCalledWith(7, expect.any(AbortSignal))
  })

  it('reports a friendly error message', async () => {
    api.fetchCoverage.mockRejectedValue(
      new AxiosError('x', 'ERR_BAD_REQUEST', undefined, null, {
        status: 403,
        data: { status: 403, message: 'You do not have access to this project' },
        headers: {},
      } as AxiosResponse),
    )

    const { result } = renderHook(() => useCoverage(7))

    await waitFor(() => expect(result.current.loading).toBe(false))
    expect(result.current.error).toBe('You do not have access to this project')
    expect(result.current.data).toBeNull()
  })

  it('keeps showing the previous result while a new one loads', async () => {
    const second = deferred<Coverage>()
    api.fetchCoverage.mockResolvedValueOnce(coverage(40)).mockReturnValueOnce(second.promise)

    const { result, rerender } = renderHook(({ revision }) => useCoverage(7, revision), {
      initialProps: { revision: 0 },
    })
    await waitFor(() => expect(result.current.data?.summary.coveragePercent).toBe(40))

    rerender({ revision: 1 })

    expect(result.current.loading).toBe(true)
    expect(result.current.data?.summary.coveragePercent).toBe(40)
    second.resolve(coverage(60))
    await waitFor(() => expect(result.current.data?.summary.coveragePercent).toBe(60))
    expect(result.current.loading).toBe(false)
  })

  it('cancels an outdated request so its late answer is ignored', async () => {
    const slow = deferred<Coverage>()
    api.fetchCoverage.mockReturnValueOnce(slow.promise).mockResolvedValueOnce(coverage(70))

    const { result, rerender } = renderHook(({ revision }) => useCoverage(7, revision), {
      initialProps: { revision: 0 },
    })
    const firstSignal = api.fetchCoverage.mock.calls[0][1] as AbortSignal
    rerender({ revision: 1 })
    await waitFor(() => expect(result.current.data?.summary.coveragePercent).toBe(70))

    expect(firstSignal.aborted).toBe(true)
    slow.resolve(coverage(10)) // the old answer arrives late
    await new Promise((r) => setTimeout(r, 0))
    expect(result.current.data?.summary.coveragePercent).toBe(70)
  })

  it('keeps the last good result when a reload fails', async () => {
    api.fetchCoverage
      .mockResolvedValueOnce(coverage(40))
      .mockRejectedValueOnce(new AxiosError('Network Error', 'ERR_NETWORK'))

    const { result, rerender } = renderHook(({ revision }) => useCoverage(7, revision), {
      initialProps: { revision: 0 },
    })
    await waitFor(() => expect(result.current.data).not.toBeNull())
    rerender({ revision: 1 })

    await waitFor(() => expect(result.current.error).not.toBeNull())
    expect(result.current.data?.summary.coveragePercent).toBe(40)
    expect(result.current.loading).toBe(false)
  })

  it('loads nothing while no project is selected', () => {
    const { result } = renderHook(() => useCoverage(null))

    expect(result.current).toEqual({ data: null, loading: false, error: null })
    expect(api.fetchCoverage).not.toHaveBeenCalled()
  })
})
