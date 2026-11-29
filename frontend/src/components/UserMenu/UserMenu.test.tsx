import { cleanup, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { fakeAuth, renderWithAuth } from '../../test/renderWithAuth'
import UserMenu from './UserMenu'

const routes = [
  { path: '/', element: <UserMenu /> },
  { path: '/login', element: <p>Login page</p> },
]

describe('UserMenu', () => {
  afterEach(cleanup)

  it("shows the logged-in user's name", () => {
    renderWithAuth(routes, fakeAuth('authenticated'))

    expect(screen.getByText('Asha Nair')).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Log out' })).toBeTruthy()
  })

  it('logs out and goes to the login page', async () => {
    const logout = vi.fn()
    const { router } = renderWithAuth(routes, fakeAuth('authenticated', { logout }))

    await userEvent.click(screen.getByRole('button', { name: 'Log out' }))

    expect(logout).toHaveBeenCalledTimes(1)
    expect(router.state.location.pathname).toBe('/login')
  })

  it('renders nothing when nobody is logged in', () => {
    const { container } = renderWithAuth(routes, fakeAuth('anonymous'))

    expect(container.textContent).toBe('')
  })
})
