import axios from 'axios'

/**
 * Backend origin, e.g. http://localhost:8080 (no trailing slash, no /api/v1).
 * Comes from VITE_API_BASE_URL at build time; in local development it falls back
 * to the default backend port so `npm run dev` works without a .env file.
 */
function resolveApiOrigin(): string {
  const fromEnv = import.meta.env.VITE_API_BASE_URL?.trim()
  if (fromEnv) {
    return fromEnv.replace(/\/+$/, '')
  }
  if (import.meta.env.DEV) {
    return 'http://localhost:8080'
  }
  // A production build without an API URL would silently call the wrong server: fail loudly instead
  throw new Error('VITE_API_BASE_URL is not set. Define it before building the frontend.')
}

export const API_ORIGIN = resolveApiOrigin()

/**
 * Shared Axios instance for every API call.
 * All endpoints are versioned under /api/v1, so callers only pass the rest of the path,
 * e.g. `httpClient.get('/health')`.
 */
export const httpClient = axios.create({
  baseURL: `${API_ORIGIN}/api/v1`,
  timeout: 15_000,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  },
})
