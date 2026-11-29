import { Navigate, Outlet, useLocation } from 'react-router'
import FullPageSpinner from '../components/FullPageSpinner/FullPageSpinner'
import { useAuth } from '../context/useAuth'

/**
 * Guards pages that need a logged-in user.
 * - Session still being restored → spinner (avoids flashing the login page on reload).
 * - Not logged in → redirect to /login, remembering the requested page so login can return there.
 * - Logged in → render the child routes.
 */
export default function ProtectedRoute() {
  const { status } = useAuth()
  const location = useLocation()

  if (status === 'loading') {
    return <FullPageSpinner label="Restoring your session…" />
  }
  if (status === 'anonymous') {
    const from = location.pathname + location.search
    // replace: the protected URL does not stay in history, so "Back" does not bounce here again
    return <Navigate to="/login" replace state={{ from }} />
  }
  return <Outlet />
}
