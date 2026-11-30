import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import ErrorBoundary from './ErrorBoundary'

let shouldThrow = true

function Fragile() {
  if (shouldThrow) {
    throw new Error('map library failed')
  }
  return <p>Map works</p>
}

const fallback = (error: Error, reset: () => void) => (
  <div>
    <p>Fallback: {error.message}</p>
    <button onClick={reset}>Try again</button>
  </div>
)

describe('ErrorBoundary', () => {
  beforeEach(() => {
    shouldThrow = true
    // React and the boundary log caught errors; keep the test output clean
    vi.spyOn(console, 'error').mockImplementation(() => {})
  })
  afterEach(cleanup)

  it('shows the fallback instead of crashing the page', () => {
    render(
      <div>
        <p>Sidebar still here</p>
        <ErrorBoundary fallback={fallback}>
          <Fragile />
        </ErrorBoundary>
      </div>,
    )

    expect(screen.getByText('Fallback: map library failed')).toBeTruthy()
    expect(screen.getByText('Sidebar still here')).toBeTruthy()
  })

  it('renders the children again after "Try again"', async () => {
    render(
      <ErrorBoundary fallback={fallback}>
        <Fragile />
      </ErrorBoundary>,
    )

    shouldThrow = false
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }))

    expect(screen.getByText('Map works')).toBeTruthy()
  })

  it('renders the children when nothing fails', () => {
    shouldThrow = false
    render(
      <ErrorBoundary fallback={fallback}>
        <Fragile />
      </ErrorBoundary>,
    )

    expect(screen.getByText('Map works')).toBeTruthy()
  })
})
