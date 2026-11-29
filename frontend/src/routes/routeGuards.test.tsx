import { cleanup, screen } from '@testing-library/react'
import { useLocation, type RouteObject } from 'react-router'
import { afterEach, describe, expect, it } from 'vitest'
import { fakeAuth, renderWithAuth } from '../test/renderWithAuth'
import GuestRoute from './GuestRoute'
import ProtectedRoute from './ProtectedRoute'
import { redirectTarget } from './redirectTarget'

/** Login stand-in that shows which page it would return to. */
function FakeLogin() {
  const location = useLocation()
  return <p>Login page (from: {String((location.state as { from?: string } | null)?.from)})</p>
}

const routes: RouteObject[] = [
  {
    element: <ProtectedRoute />,
    children: [
      { path: '/', element: <p>Map page</p> },
      { path: '/projects/:id', element: <p>Project page</p> },
    ],
  },
  {
    element: <GuestRoute />,
    children: [
      { path: '/login', element: <FakeLogin /> },
      { path: '/register', element: <p>Register page</p> },
    ],
  },
]

describe('ProtectedRoute', () => {
  afterEach(cleanup)

  it('shows protected pages to logged-in users', () => {
    renderWithAuth(routes, fakeAuth('authenticated'), '/')

    expect(screen.getByText('Map page')).toBeTruthy()
  })

  it('redirects anonymous users to login and remembers the requested page', () => {
    const { router } = renderWithAuth(routes, fakeAuth('anonymous'), '/projects/42?tab=towers')

    expect(router.state.location.pathname).toBe('/login')
    expect(screen.getByText('Login page (from: /projects/42?tab=towers)')).toBeTruthy()
    expect(screen.queryByText('Project page')).toBeNull()
  })

  it('shows a spinner, not the login page, while the session is being restored', () => {
    const { router } = renderWithAuth(routes, fakeAuth('loading'), '/')

    expect(screen.getByRole('status').textContent).toContain('Restoring your session')
    expect(router.state.location.pathname).toBe('/')
  })
})

describe('GuestRoute', () => {
  afterEach(cleanup)

  it('shows login and register to anonymous users', () => {
    renderWithAuth(routes, fakeAuth('anonymous'), '/register')

    expect(screen.getByText('Register page')).toBeTruthy()
  })

  it('sends logged-in users to the map', () => {
    const { router } = renderWithAuth(routes, fakeAuth('authenticated'), '/login')

    expect(router.state.location.pathname).toBe('/')
    expect(screen.getByText('Map page')).toBeTruthy()
  })

  it('sends logged-in users to the page they originally asked for', () => {
    const { router } = renderWithAuth(routes, fakeAuth('authenticated'), {
      pathname: '/login',
      state: { from: '/projects/42' },
    })

    expect(router.state.location.pathname).toBe('/projects/42')
  })
})

describe('redirectTarget', () => {
  it.each([
    [{ from: '/projects/1?x=2' }, '/projects/1?x=2'],
    [null, '/'],
    [{}, '/'],
    [{ from: 42 }, '/'],
    // Open-redirect attempts are ignored
    [{ from: '//evil.example' }, '/'],
    [{ from: 'https://evil.example' }, '/'],
  ])('%j → %s', (state, expected) => {
    expect(redirectTarget(state)).toBe(expected)
  })
})
