import { createBrowserRouter } from 'react-router'
import AppLayout from '../components/AppLayout/AppLayout'
import MapPage from '../pages/MapPage'

/** All application routes in one place. */
export const router = createBrowserRouter([
  {
    path: '/',
    element: <AppLayout />,
    children: [{ index: true, element: <MapPage /> }],
  },
])
