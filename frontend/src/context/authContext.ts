import { createContext } from 'react'
import type { LoginRequest, RegisterRequest, User } from '../features/auth/types'

/**
 * - loading: checking a stored session at startup (show a spinner, not the login page)
 * - authenticated: `user` is set
 * - anonymous: not logged in
 */
export type AuthStatus = 'loading' | 'authenticated' | 'anonymous'

export interface AuthContextValue {
  status: AuthStatus
  user: User | null
  isAuthenticated: boolean
  /** Rejects with the Axios error on failure (e.g. 401 wrong credentials, 429 rate limited). */
  login: (credentials: LoginRequest) => Promise<User>
  /** Rejects with the Axios error on failure (e.g. 400 validation, 409 email taken). */
  register: (data: RegisterRequest) => Promise<User>
  logout: () => void
}

/** null outside an AuthProvider; useAuth() turns that into a clear error. */
export const AuthContext = createContext<AuthContextValue | null>(null)
