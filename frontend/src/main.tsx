import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from 'react-router/dom'
import './index.css'
import { AuthProvider } from './context/AuthProvider'
import { setupAuth } from './features/auth/setupAuth'
import { router } from './routes/router'

// Attach JWT handling to the API client before anything can make a request
setupAuth()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AuthProvider>
      <RouterProvider router={router} />
    </AuthProvider>
  </StrictMode>,
)
