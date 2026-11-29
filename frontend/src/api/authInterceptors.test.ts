import axios, {
  AxiosError,
  AxiosHeaders,
  type AxiosInstance,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { installAuthInterceptors, isHttpError, type RefreshTokens } from './authInterceptors'
import { tokenStore } from './tokenStore'

/** A fake backend: decides the response for each request. */
type Handler = (config: InternalAxiosRequestConfig) => { status: number; data?: unknown }

function createClient(handler: Handler): {
  client: AxiosInstance
  seen: InternalAxiosRequestConfig[]
} {
  const seen: InternalAxiosRequestConfig[] = []
  const client = axios.create({
    baseURL: 'http://api.test/api/v1',
    // Replaces the network: every request goes to the handler
    adapter: async (config) => {
      seen.push(config)
      const { status, data } = handler(config)
      const response: AxiosResponse = {
        data,
        status,
        statusText: String(status),
        headers: {},
        config,
      }
      if (status >= 400) {
        throw new AxiosError(`HTTP ${status}`, 'ERR_BAD_RESPONSE', config, null, response)
      }
      return response
    },
  })
  return { client, seen }
}

const authHeader = (config: InternalAxiosRequestConfig) =>
  AxiosHeaders.from(config.headers).get('Authorization')

describe('auth interceptors', () => {
  let uninstall: (() => void) | undefined
  let refreshTokens: ReturnType<typeof vi.fn<RefreshTokens>>

  beforeEach(() => {
    refreshTokens = vi.fn<RefreshTokens>(async () => ({
      accessToken: 'new-access',
      refreshToken: 'new-refresh',
    }))
  })

  afterEach(() => {
    uninstall?.()
    tokenStore.clear()
    localStorage.clear()
  })

  /** Server that accepts only the "new-access" token on protected endpoints. */
  const acceptsOnlyNewToken: Handler = (config) =>
    authHeader(config) === 'Bearer new-access' ? { status: 200, data: 'ok' } : { status: 401 }

  it('adds the Bearer token to requests', async () => {
    tokenStore.setTokens({ accessToken: 'access-1', refreshToken: 'refresh-1' })
    const { client, seen } = createClient(() => ({ status: 200 }))
    uninstall = installAuthInterceptors(client, refreshTokens)

    await client.get('/projects')

    expect(authHeader(seen[0])).toBe('Bearer access-1')
  })

  it('sends no Authorization header when logged out or calling auth endpoints', async () => {
    const { client, seen } = createClient(() => ({ status: 200 }))
    uninstall = installAuthInterceptors(client, refreshTokens)

    await client.get('/health')
    tokenStore.setTokens({ accessToken: 'access-1', refreshToken: 'refresh-1' })
    await client.post('/auth/login', {})

    expect(authHeader(seen[0])).toBeFalsy()
    expect(authHeader(seen[1])).toBeFalsy()
  })

  it('refreshes once on 401 and retries the request with the new token', async () => {
    tokenStore.setTokens({ accessToken: 'expired', refreshToken: 'refresh-1' })
    const { client, seen } = createClient(acceptsOnlyNewToken)
    uninstall = installAuthInterceptors(client, refreshTokens)

    const response = await client.get('/projects')

    expect(response.data).toBe('ok')
    expect(refreshTokens).toHaveBeenCalledWith('refresh-1')
    expect(seen).toHaveLength(2)
    expect(tokenStore.getAccessToken()).toBe('new-access')
    expect(tokenStore.getRefreshToken()).toBe('new-refresh')
  })

  it('shares a single refresh between requests that fail at the same time', async () => {
    tokenStore.setTokens({ accessToken: 'expired', refreshToken: 'refresh-1' })
    const { client } = createClient(acceptsOnlyNewToken)
    uninstall = installAuthInterceptors(client, refreshTokens)

    const results = await Promise.all([client.get('/a'), client.get('/b'), client.get('/c')])

    expect(results.map((r) => r.data)).toEqual(['ok', 'ok', 'ok'])
    expect(refreshTokens).toHaveBeenCalledTimes(1)
  })

  it('ends the session when the refresh token is rejected', async () => {
    tokenStore.setTokens({ accessToken: 'expired', refreshToken: 'refresh-1' })
    const { client } = createClient(() => ({ status: 401 }))
    const rejected = new AxiosError('HTTP 401', 'ERR_BAD_RESPONSE', undefined, null, {
      status: 401,
    } as AxiosResponse)
    refreshTokens.mockRejectedValue(rejected)
    const sessionEnded = vi.fn()
    const unsubscribe = tokenStore.onSessionEnded(sessionEnded)
    uninstall = installAuthInterceptors(client, refreshTokens)

    const error = await client.get('/projects').catch((e: unknown) => e)

    expect(isHttpError(error, 401)).toBe(true)
    expect(tokenStore.getAccessToken()).toBeNull()
    expect(tokenStore.getRefreshToken()).toBeNull()
    expect(sessionEnded).toHaveBeenCalledTimes(1)
    unsubscribe()
  })

  it('keeps the session when refreshing fails for a temporary reason', async () => {
    tokenStore.setTokens({ accessToken: 'expired', refreshToken: 'refresh-1' })
    const { client } = createClient(() => ({ status: 401 }))
    refreshTokens.mockRejectedValue(new AxiosError('Network Error', 'ERR_NETWORK'))
    const sessionEnded = vi.fn()
    const unsubscribe = tokenStore.onSessionEnded(sessionEnded)
    uninstall = installAuthInterceptors(client, refreshTokens)

    await expect(client.get('/projects')).rejects.toBeInstanceOf(AxiosError)

    expect(tokenStore.getRefreshToken()).toBe('refresh-1')
    expect(sessionEnded).not.toHaveBeenCalled()
    unsubscribe()
  })

  it('retries only once, even if the new token is also rejected', async () => {
    tokenStore.setTokens({ accessToken: 'expired', refreshToken: 'refresh-1' })
    const { client, seen } = createClient(() => ({ status: 401 }))
    uninstall = installAuthInterceptors(client, refreshTokens)

    await expect(client.get('/projects')).rejects.toBeInstanceOf(AxiosError)

    expect(refreshTokens).toHaveBeenCalledTimes(1)
    expect(seen).toHaveLength(2)
  })

  it('does not try to refresh for auth endpoints or without a refresh token', async () => {
    const { client } = createClient(() => ({ status: 401 }))
    uninstall = installAuthInterceptors(client, refreshTokens)

    await expect(client.get('/projects')).rejects.toBeInstanceOf(AxiosError)
    tokenStore.setTokens({ accessToken: 'a', refreshToken: 'r' })
    await expect(client.post('/auth/login', {})).rejects.toBeInstanceOf(AxiosError)

    expect(refreshTokens).not.toHaveBeenCalled()
  })
})
