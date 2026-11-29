import { Navigate, Outlet, useLocation } from 'react-router'
import FullPageSpinner from '../components/FullPageSpinner/FullPageSpinner'
import { useAuth } from '../context/useAuth'
import { redirectTarget } from './redirectTarget'

/**
 * Pages only for logged-out users (login, register).
 * Logged-in users are sent on: to the page they originally asked for, or the map.
 */
export default function GuestRoute() {
  const { status } = useAuth()
  const location = useLocation()

  if (status === 'loading') {
    return <FullPageSpinner />
  }
  if (status === 'authenticated') {
    return <Navigate to={redirectTarget(location.state)} replace />
  }
  return <Outlet />
}
