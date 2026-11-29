import { createBrowserRouter } from 'react-router'
import AppLayout from '../components/AppLayout/AppLayout'
import LoginPage from '../pages/LoginPage'
import MapPage from '../pages/MapPage'
import RegisterPage from '../pages/RegisterPage'

/** All application routes in one place. */
export const router = createBrowserRouter([
  {
    path: '/',
    element: <AppLayout />,
    children: [{ index: true, element: <MapPage /> }],
  },
  { path: '/login', element: <LoginPage /> },
  { path: '/register', element: <RegisterPage /> },
])
