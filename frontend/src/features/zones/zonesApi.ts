import { httpClient } from '../../api/httpClient'
import type { NoBuildZone, NoBuildZoneRequest } from './types'

const zonesUrl = (projectId: number) => `/projects/${projectId}/no-build-zones`

export async function fetchZones(projectId: number): Promise<NoBuildZone[]> {
  const response = await httpClient.get<NoBuildZone[]>(zonesUrl(projectId))
  return response.data
}

export async function createZone(
  projectId: number,
  data: NoBuildZoneRequest,
): Promise<NoBuildZone> {
  const response = await httpClient.post<NoBuildZone>(zonesUrl(projectId), data)
  return response.data
}

/** Full replace: used to rename (same bounds) or resize. */
export async function updateZone(
  projectId: number,
  zoneId: number,
  data: NoBuildZoneRequest,
): Promise<NoBuildZone> {
  const response = await httpClient.put<NoBuildZone>(`${zonesUrl(projectId)}/${zoneId}`, data)
  return response.data
}

export async function deleteZone(projectId: number, zoneId: number): Promise<void> {
  await httpClient.delete(`${zonesUrl(projectId)}/${zoneId}`)
}
