import { AxiosError, AxiosHeaders, type AxiosResponse } from 'axios'
import { describe, expect, it } from 'vitest'
import { NETWORK_ERROR_MESSAGE, UNEXPECTED_ERROR_MESSAGE, toApiError } from './apiError'

function httpError(
  status: number,
  data?: unknown,
  headers: Record<string, string> = {},
): AxiosError {
  const response = {
    status,
    data,
    headers,
    statusText: '',
    config: { headers: new AxiosHeaders() },
  } as AxiosResponse
  return new AxiosError(`HTTP ${status}`, 'ERR_BAD_REQUEST', undefined, null, response)
}

const body = (status: number, message: string) => ({
  timestamp: '2026-01-01T00:00:00Z',
  status,
  error: 'x',
  message,
  path: '/api/v1/auth/login',
})

describe('toApiError', () => {
  it('uses the backend message for client errors', () => {
    expect(toApiError(httpError(401, body(401, 'Invalid email or password')))).toEqual({
      status: 401,
      message: 'Invalid email or password',
    })
    expect(
      toApiError(httpError(409, body(409, 'An account with this email already exists'))),
    ).toEqual({
      status: 409,
      message: 'An account with this email already exists',
    })
  })

  it('turns 429 into a wait message using Retry-After', () => {
    expect(toApiError(httpError(429, body(429, 'Too many'), { 'retry-after': '42' }))).toEqual({
      status: 429,
      retryAfterSeconds: 42,
      message: 'Too many attempts. Please try again in 42 seconds.',
    })
    expect(toApiError(httpError(429)).message).toBe(
      'Too many attempts. Please wait a moment and try again.',
    )
  })

  it('never shows server error details', () => {
    expect(toApiError(httpError(500, body(500, 'NullPointerException at line 42')))).toEqual({
      status: 500,
      message: UNEXPECTED_ERROR_MESSAGE,
    })
  })

  it('reports unreachable servers as a network problem', () => {
    expect(toApiError(new AxiosError('Network Error', 'ERR_NETWORK'))).toEqual({
      message: NETWORK_ERROR_MESSAGE,
    })
  })

  it('falls back to a generic message for unknown errors and bodies', () => {
    expect(toApiError(new Error('boom')).message).toBe(UNEXPECTED_ERROR_MESSAGE)
    expect(toApiError(httpError(400, '<html>bad gateway</html>')).message).toBe(
      UNEXPECTED_ERROR_MESSAGE,
    )
  })
})
