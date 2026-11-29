import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { isHttpError } from '../api/authInterceptors'
import { REFRESH_TOKEN_KEY, tokenStore } from '../api/tokenStore'
import { fetchCurrentUser, loginRequest, registerRequest } from '../features/auth/authApi'
import type { AuthResponse, LoginRequest, RegisterRequest, User } from '../features/auth/types'
import { AuthContext, type AuthContextValue, type AuthStatus } from './authContext'

interface AuthState {
  status: AuthStatus
  user: User | null
}

const ANONYMOUS: AuthState = { status: 'anonymous', user: null }

/**
 * Holds the logged-in user for the whole app.
 * - At startup, a stored refresh token silently restores the session (via GET /auth/me; the Axios
 *   interceptor refreshes the access token on the way).
 * - When a token refresh fails anywhere in the app, the user is logged out here.
 * - Logging out in one browser tab logs out the other tabs too.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<AuthState>(() =>
    tokenStore.getRefreshToken() ? { status: 'loading', user: null } : ANONYMOUS,
  )

  // Restore a stored session once at startup
  useEffect(() => {
    if (!tokenStore.getRefreshToken()) {
      return
    }
    let cancelled = false
    fetchCurrentUser()
      .then((user) => {
        if (!cancelled) setState({ status: 'authenticated', user })
      })
      .catch((error: unknown) => {
        if (cancelled) return
        // 401 = session really expired (interceptor already cleared the tokens).
        // Anything else (e.g. backend unreachable) keeps the refresh token for the next visit.
        if (isHttpError(error, 401)) tokenStore.clear()
        setState(ANONYMOUS)
      })
    return () => {
      cancelled = true
    }
  }, [])

  // A failed token refresh anywhere in the app ends the session
  useEffect(() => tokenStore.onSessionEnded(() => setState(ANONYMOUS)), [])

  // Logout in another tab removes the refresh token from shared localStorage
  useEffect(() => {
    const onStorage = (event: StorageEvent) => {
      if (event.key === REFRESH_TOKEN_KEY && event.newValue === null) {
        tokenStore.clear()
        setState(ANONYMOUS)
      }
    }
    window.addEventListener('storage', onStorage)
    return () => window.removeEventListener('storage', onStorage)
  }, [])

  const startSession = useCallback((response: AuthResponse): User => {
    tokenStore.setTokens(response)
    setState({ status: 'authenticated', user: response.user })
    return response.user
  }, [])

  const login = useCallback(
    async (credentials: LoginRequest) => startSession(await loginRequest(credentials)),
    [startSession],
  )

  const register = useCallback(
    async (data: RegisterRequest) => startSession(await registerRequest(data)),
    [startSession],
  )

  // Stateless JWTs: logging out means forgetting the tokens on this device
  const logout = useCallback(() => {
    tokenStore.clear()
    setState(ANONYMOUS)
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({
      status: state.status,
      user: state.user,
      isAuthenticated: state.status === 'authenticated',
      login,
      register,
      logout,
    }),
    [state, login, register, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
