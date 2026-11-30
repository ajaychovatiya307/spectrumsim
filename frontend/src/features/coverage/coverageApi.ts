import { httpClient } from '../../api/httpClient'
import type { Coverage } from './types'

export async function fetchCoverage(projectId: number, signal?: AbortSignal): Promise<Coverage> {
  const response = await httpClient.get<Coverage>(`/projects/${projectId}/coverage`, { signal })
  return response.data
}
