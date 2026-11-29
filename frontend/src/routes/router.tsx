import { createBrowserRouter } from 'react-router'
import AppLayout from '../components/AppLayout/AppLayout'
import LoginPage from '../pages/LoginPage'
import MapPage from '../pages/MapPage'
import RegisterPage from '../pages/RegisterPage'
import GuestRoute from './GuestRoute'
import ProtectedRoute from './ProtectedRoute'

/** All application routes in one place. */
export const router = createBrowserRouter([
  {
    // Everything inside needs a logged-in user
    element: <ProtectedRoute />,
    children: [
      {
        path: '/',
        element: <AppLayout />,
        children: [{ index: true, element: <MapPage /> }],
      },
    ],
  },
  {
    // Only for logged-out users
    element: <GuestRoute />,
    children: [
      { path: '/login', element: <LoginPage /> },
      { path: '/register', element: <RegisterPage /> },
    ],
  },
])
