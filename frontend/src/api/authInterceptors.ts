import axios, { type AxiosError, type AxiosInstance, type InternalAxiosRequestConfig } from 'axios'
import { tokenStore, type Tokens } from './tokenStore'

/** Endpoints that must never trigger a token refresh (they are how you get tokens in the first place). */
const AUTH_ENDPOINTS = ['/auth/login', '/auth/register', '/auth/refresh']

/** Marks a request that was already retried once after a refresh, so it is never retried twice. */
interface RetriableConfig extends InternalAxiosRequestConfig {
  _retriedAfterRefresh?: boolean
}

/** Gets a new token pair using the stored refresh token. Provided by the caller to avoid an import cycle. */
export type RefreshTokens = (refreshToken: string) => Promise<Tokens>

/** The backend refused the refresh token itself (invalid, expired, user deleted). */
function isSessionRejected(status: number | undefined): boolean {
  return status === 400 || status === 401
}

function isAuthEndpoint(url: string | undefined): boolean {
  return AUTH_ENDPOINTS.some((endpoint) => url?.endsWith(endpoint))
}

/**
 * Adds JWT handling to an Axios instance:
 * 1. Every request gets `Authorization: Bearer <access token>` when the user is logged in.
 * 2. When a request fails with 401 (access token expired), the refresh token is exchanged for new tokens
 *    and the request is retried once.
 *    - Many requests failing at the same time share ONE refresh call ("single flight").
 *    - If refreshing fails, the tokens are cleared and the app is told the session has ended.
 *
 * Returns a function that removes the interceptors (used by tests).
 */
export function installAuthInterceptors(
  client: AxiosInstance,
  refreshTokens: RefreshTokens,
): () => void {
  let refreshInFlight: Promise<string> | null = null

  /** Refreshes once; concurrent callers wait for the same promise. Resolves to the new access token. */
  function refreshAccessToken(): Promise<string> {
    if (!refreshInFlight) {
      const refreshToken = tokenStore.getRefreshToken()
      refreshInFlight = (
        refreshToken
          ? refreshTokens(refreshToken)
          : Promise.reject(new Error('No refresh token stored'))
      )
        .then((tokens) => {
          tokenStore.setTokens(tokens)
          return tokens.accessToken
        })
        .catch((error: unknown) => {
          // Only a rejected refresh token ends the session. A network error or 429 (rate limited)
          // is temporary: keep the tokens so the next attempt can succeed.
          if (!axios.isAxiosError(error) || isSessionRejected(error.response?.status)) {
            tokenStore.clear({ notify: true })
          }
          throw error
        })
        .finally(() => {
          refreshInFlight = null
        })
    }
    return refreshInFlight
  }

  const requestInterceptor = client.interceptors.request.use((config) => {
    const accessToken = tokenStore.getAccessToken()
    if (accessToken && !isAuthEndpoint(config.url)) {
      config.headers.set('Authorization', `Bearer ${accessToken}`)
    }
    return config
  })

  const responseInterceptor = client.interceptors.response.use(
    (response) => response,
    async (error: AxiosError) => {
      const original = error.config as RetriableConfig | undefined
      const shouldRefresh =
        error.response?.status === 401 &&
        original !== undefined &&
        !original._retriedAfterRefresh &&
        !isAuthEndpoint(original.url) &&
        tokenStore.getRefreshToken() !== null

      if (!shouldRefresh) {
        throw error
      }

      original._retriedAfterRefresh = true
      // If this fails the session is over: the original 401 is what the caller sees
      const newAccessToken = await refreshAccessToken().catch(() => {
        throw error
      })
      original.headers.set('Authorization', `Bearer ${newAccessToken}`)
      return client(original)
    },
  )

  return () => {
    client.interceptors.request.eject(requestInterceptor)
    client.interceptors.response.eject(responseInterceptor)
  }
}

/** True for Axios errors with the given HTTP status. */
export function isHttpError(error: unknown, status: number): boolean {
  return axios.isAxiosError(error) && error.response?.status === status
}
