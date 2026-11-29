import axios from 'axios'

/** Standard error body returned by the backend for every failed request. */
export interface ApiErrorBody {
  timestamp: string
  status: number
  error: string
  message: string
  path: string
}

export interface ApiError {
  /** HTTP status, or undefined when the server could not be reached at all. */
  status?: number
  /** Human-readable message, safe to show in the UI. */
  message: string
  /** Seconds to wait before retrying (from the Retry-After header on 429). */
  retryAfterSeconds?: number
}

export const NETWORK_ERROR_MESSAGE = 'Cannot reach the server. Check your connection and try again.'
export const UNEXPECTED_ERROR_MESSAGE = 'Something went wrong. Please try again.'

function isApiErrorBody(data: unknown): data is ApiErrorBody {
  return (
    typeof data === 'object' &&
    data !== null &&
    typeof (data as ApiErrorBody).message === 'string' &&
    typeof (data as ApiErrorBody).status === 'number'
  )
}

/** Turns anything thrown by an API call into a status + a message that can be shown to the user. */
export function toApiError(error: unknown): ApiError {
  if (!axios.isAxiosError(error)) {
    return { message: UNEXPECTED_ERROR_MESSAGE }
  }
  const response = error.response
  if (!response) {
    // No response: server down, network offline, CORS blocked or timeout
    return { message: NETWORK_ERROR_MESSAGE }
  }

  const status = response.status
  if (status === 429) {
    const header = Number(response.headers?.['retry-after'])
    const retryAfterSeconds = Number.isFinite(header) && header > 0 ? header : undefined
    return {
      status,
      retryAfterSeconds,
      message: retryAfterSeconds
        ? `Too many attempts. Please try again in ${retryAfterSeconds} seconds.`
        : 'Too many attempts. Please wait a moment and try again.',
    }
  }
  if (status >= 500) {
    // Never show internal server details
    return { status, message: UNEXPECTED_ERROR_MESSAGE }
  }
  return {
    status,
    message: isApiErrorBody(response.data) ? response.data.message : UNEXPECTED_ERROR_MESSAGE,
  }
}
