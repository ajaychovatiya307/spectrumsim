import { httpClient } from '../../api/httpClient'
import type { Page, Project, ProjectRequest } from './types'

export const PROJECTS_PAGE_SIZE = 12

export async function fetchProjects(
  page: number,
  size = PROJECTS_PAGE_SIZE,
): Promise<Page<Project>> {
  const response = await httpClient.get<Page<Project>>('/projects', {
    params: { page, size, sort: 'updatedAt,desc' },
  })
  return response.data
}

export async function fetchProject(id: number): Promise<Project> {
  const response = await httpClient.get<Project>(`/projects/${id}`)
  return response.data
}

export async function createProject(data: ProjectRequest): Promise<Project> {
  const response = await httpClient.post<Project>('/projects', data)
  return response.data
}

export async function updateProject(id: number, data: ProjectRequest): Promise<Project> {
  const response = await httpClient.put<Project>(`/projects/${id}`, data)
  return response.data
}

export async function deleteProject(id: number): Promise<void> {
  await httpClient.delete(`/projects/${id}`)
}

/** Copies the project and all its towers as "<name> – Plan B" (or the next free letter). */
export async function duplicateProject(id: number): Promise<Project> {
  const response = await httpClient.post<Project>(`/projects/${id}/duplicate`)
  return response.data
}
