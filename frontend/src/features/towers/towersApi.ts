import { httpClient } from '../../api/httpClient'
import type { Tower, TowerRequest, TowerTypeInfo } from './types'

const towersUrl = (projectId: number) => `/projects/${projectId}/towers`

export async function fetchTowers(projectId: number): Promise<Tower[]> {
  const response = await httpClient.get<Tower[]>(towersUrl(projectId))
  return response.data
}

export async function createTower(projectId: number, data: TowerRequest): Promise<Tower> {
  const response = await httpClient.post<Tower>(towersUrl(projectId), data)
  return response.data
}

/** Full replace: send every value of the tower (e.g. after moving it). */
export async function updateTower(
  projectId: number,
  towerId: number,
  data: TowerRequest,
): Promise<Tower> {
  const response = await httpClient.put<Tower>(`${towersUrl(projectId)}/${towerId}`, data)
  return response.data
}

export async function deleteTower(projectId: number, towerId: number): Promise<void> {
  await httpClient.delete(`${towersUrl(projectId)}/${towerId}`)
}

export async function fetchTowerTypes(): Promise<TowerTypeInfo[]> {
  const response = await httpClient.get<TowerTypeInfo[]>('/tower-types')
  return response.data
}
