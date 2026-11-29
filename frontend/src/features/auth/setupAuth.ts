import { installAuthInterceptors } from '../../api/authInterceptors'
import { httpClient } from '../../api/httpClient'
import { refreshRequest } from './authApi'

let installed = false

/**
 * Connects JWT handling to the shared Axios client. Call once at startup, before the first API request.
 * Lives here (not in httpClient.ts) because the refresh call itself uses httpClient: putting it there
 * would create an import cycle.
 */
export function setupAuth(): void {
  if (installed) {
    return
  }
  installed = true
  installAuthInterceptors(httpClient, async (refreshToken) => {
    const response = await refreshRequest(refreshToken)
    return { accessToken: response.accessToken, refreshToken: response.refreshToken }
  })
}
