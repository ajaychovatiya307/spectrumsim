import { httpClient } from '../../api/httpClient'
import type { Suggestion } from './types'

/** Asks the backend for the next best tower. Nothing is created until the tower is posted. */
export async function requestSuggestion(projectId: number): Promise<Suggestion> {
  const response = await httpClient.post<Suggestion>(`/projects/${projectId}/suggest`)
  return response.data
}
