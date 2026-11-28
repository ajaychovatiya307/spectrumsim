import { httpClient } from '../../api/httpClient'

/** Shape of GET /api/v1/health (matches the backend HealthResponse DTO). */
export interface HealthResponse {
  status: string
  service: string
  timestamp: string
}

export async function fetchHealth(signal?: AbortSignal): Promise<HealthResponse> {
  const response = await httpClient.get<HealthResponse>('/health', { signal })
  return response.data
}
