import { render } from '@testing-library/react'
import { createMemoryRouter, RouterProvider, type RouteObject } from 'react-router'
import { vi } from 'vitest'
import { AuthContext, type AuthContextValue, type AuthStatus } from '../context/authContext'
import type { User } from '../features/auth/types'

export const TEST_USER: User = {
  id: 7,
  name: 'Asha Nair',
  email: 'asha@example.com',
  role: 'USER',
  createdAt: '2026-01-01T00:00:00Z',
}

/** A fake auth state for component tests: no backend, no tokens. */
export function fakeAuth(
  status: AuthStatus,
  overrides: Partial<AuthContextValue> = {},
): AuthContextValue {
  return {
    status,
    user: status === 'authenticated' ? TEST_USER : null,
    isAuthenticated: status === 'authenticated',
    login: vi.fn(),
    register: vi.fn(),
    logout: vi.fn(),
    ...overrides,
  }
}

/** Renders routes in an in-memory router (no real browser URL) with the given auth state. */
export function renderWithAuth(
  routes: RouteObject[],
  auth: AuthContextValue,
  initialEntry: string | { pathname: string; state?: unknown } = '/',
) {
  const router = createMemoryRouter(routes, { initialEntries: [initialEntry] })
  const result = render(
    <AuthContext.Provider value={auth}>
      <RouterProvider router={router} />
    </AuthContext.Provider>,
  )
  return { ...result, router }
}
