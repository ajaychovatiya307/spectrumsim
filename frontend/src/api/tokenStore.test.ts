import { afterEach, describe, expect, it, vi } from 'vitest'
import { REFRESH_TOKEN_KEY, tokenStore } from './tokenStore'

describe('tokenStore', () => {
  afterEach(() => {
    tokenStore.clear()
    localStorage.clear()
  })

  it('keeps the access token in memory and the refresh token in localStorage', () => {
    tokenStore.setTokens({ accessToken: 'access-1', refreshToken: 'refresh-1' })

    expect(tokenStore.getAccessToken()).toBe('access-1')
    expect(tokenStore.getRefreshToken()).toBe('refresh-1')
    expect(localStorage.getItem(REFRESH_TOKEN_KEY)).toBe('refresh-1')
    // The access token is never written to storage
    expect(JSON.stringify(localStorage)).not.toContain('access-1')
  })

  it('clear() removes both tokens', () => {
    tokenStore.setTokens({ accessToken: 'a', refreshToken: 'r' })

    tokenStore.clear()

    expect(tokenStore.getAccessToken()).toBeNull()
    expect(tokenStore.getRefreshToken()).toBeNull()
  })

  it('notifies session-ended listeners only when asked to', () => {
    const listener = vi.fn()
    const unsubscribe = tokenStore.onSessionEnded(listener)

    tokenStore.clear()
    expect(listener).not.toHaveBeenCalled()

    tokenStore.clear({ notify: true })
    expect(listener).toHaveBeenCalledTimes(1)

    unsubscribe()
    tokenStore.clear({ notify: true })
    expect(listener).toHaveBeenCalledTimes(1)
  })

  it('keeps working when localStorage is unavailable', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('blocked')
    })
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new Error('blocked')
    })

    expect(() => tokenStore.setTokens({ accessToken: 'a', refreshToken: 'r' })).not.toThrow()
    expect(tokenStore.getAccessToken()).toBe('a')
    expect(tokenStore.getRefreshToken()).toBeNull()
  })
})
