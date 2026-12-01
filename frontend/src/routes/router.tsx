import { createBrowserRouter, Navigate } from 'react-router'
import AppLayout from '../components/AppLayout/AppLayout'
import ComparePage from '../pages/ComparePage'
import LoginPage from '../pages/LoginPage'
import ProjectMapPage from '../pages/ProjectMapPage'
import ProjectsPage from '../pages/ProjectsPage'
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
        children: [
          // Home is the projects list
          { index: true, element: <Navigate to="/projects" replace /> },
          { path: 'projects', element: <ProjectsPage /> },
          { path: 'projects/:id', element: <ProjectMapPage /> },
          { path: 'compare', element: <ComparePage /> },
        ],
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
