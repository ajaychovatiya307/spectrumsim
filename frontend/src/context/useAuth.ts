import { useContext } from 'react'
import { AuthContext, type AuthContextValue } from './authContext'

/** Access the auth state and actions. Must be used inside <AuthProvider>. */
export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used inside <AuthProvider>')
  }
  return context
}
