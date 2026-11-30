import { Component, type ErrorInfo, type ReactNode } from 'react'

interface ErrorBoundaryProps {
  children: ReactNode
  /** What to show instead of the crashed children. `reset` renders them again. */
  fallback: (error: Error, reset: () => void) => ReactNode
}

interface ErrorBoundaryState {
  error: Error | null
}

/**
 * Catches errors thrown while rendering its children (e.g. a map library failing) and shows a fallback
 * instead of unmounting the whole page, which would leave a blank screen.
 * Must be a class component: React only offers error catching through componentDidCatch.
 * Note: errors in event handlers and async code are not caught here; those are handled where they happen.
 */
export default class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  state: ErrorBoundaryState = { error: null }

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return { error }
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    // Visible in the browser console for debugging; a production app would also send it to error tracking
    console.error('Rendering error caught by ErrorBoundary', error, info.componentStack)
  }

  private reset = () => this.setState({ error: null })

  render() {
    if (this.state.error) {
      return this.props.fallback(this.state.error, this.reset)
    }
    return this.props.children
  }
}
