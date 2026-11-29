import { cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as projectsApi from '../features/projects/projectsApi'
import type { Page, Project } from '../features/projects/types'
import ProjectsPage from './ProjectsPage'

vi.mock('../features/projects/projectsApi')
const api = vi.mocked(projectsApi)

function project(id: number, overrides: Partial<Project> = {}): Project {
  return {
    id,
    name: `Project ${id}`,
    description: null,
    minLat: 8.42,
    minLng: 76.84,
    maxLat: 8.62,
    maxLng: 77.04,
    towerCount: 0,
    createdAt: '2026-11-01T10:00:00Z',
    updatedAt: '2026-11-20T10:00:00Z',
    ...overrides,
  }
}

function page(content: Project[], totalPages = 1): Page<Project> {
  return { content, page: 0, size: 12, totalElements: content.length, totalPages }
}

function renderPage() {
  const router = createMemoryRouter(
    [
      { path: '/projects', element: <ProjectsPage /> },
      { path: '/projects/:id', element: <p>Map of project</p> },
    ],
    { initialEntries: ['/projects'] },
  )
  return { ...render(<RouterProvider router={router} />), router }
}

describe('ProjectsPage', () => {
  beforeEach(() => vi.resetAllMocks())
  afterEach(cleanup)

  it('shows an empty state with a create button when there are no projects', async () => {
    api.fetchProjects.mockResolvedValue(page([]))

    renderPage()

    expect(await screen.findByText('No projects yet')).toBeTruthy()
    expect(screen.getByRole('button', { name: 'Create your first project' })).toBeTruthy()
  })

  it('lists projects with tower count, area and links to the map', async () => {
    api.fetchProjects.mockResolvedValue(
      page([project(1, { name: 'Trivandrum 5G', towerCount: 8, description: 'Phase 1' })]),
    )

    renderPage()

    const card = (await screen.findByText('Trivandrum 5G')).closest('li')!
    expect(within(card).getByText('8 towers')).toBeTruthy()
    expect(within(card).getByText('Phase 1')).toBeTruthy()
    expect(within(card).getByText('22.0 × 22.3 km')).toBeTruthy()
    expect(within(card).getByRole('link', { name: 'Open map' }).getAttribute('href')).toBe(
      '/projects/1',
    )
  })

  it('shows an error with a retry button when loading fails', async () => {
    api.fetchProjects
      .mockRejectedValueOnce(new Error('down'))
      .mockResolvedValueOnce(page([project(1)]))

    renderPage()

    expect(await screen.findByRole('alert')).toBeTruthy()
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }))
    expect(await screen.findByText('Project 1')).toBeTruthy()
  })

  it('creates a project through the form and refreshes the list', async () => {
    api.fetchProjects
      .mockResolvedValueOnce(page([]))
      .mockResolvedValueOnce(page([project(5, { name: 'Kochi' })]))
    api.createProject.mockResolvedValue(project(5, { name: 'Kochi' }))

    renderPage()
    await userEvent.click(await screen.findByRole('button', { name: 'New project' }))
    await userEvent.type(screen.getByLabelText('Name'), 'Kochi')
    await userEvent.click(screen.getByRole('button', { name: 'Create project' }))

    expect(api.createProject).toHaveBeenCalledWith({
      name: 'Kochi',
      description: null,
      minLat: 8.42,
      minLng: 76.84,
      maxLat: 8.62,
      maxLng: 77.04,
    })
    expect(await screen.findByText('Project “Kochi” created.')).toBeTruthy()
    expect(await screen.findByRole('link', { name: 'Kochi' })).toBeTruthy()
  })

  it('does not submit an invalid form', async () => {
    api.fetchProjects.mockResolvedValue(page([]))

    renderPage()
    await userEvent.click(await screen.findByRole('button', { name: 'New project' }))
    await userEvent.click(screen.getByRole('button', { name: 'Create project' }))

    expect(screen.getByText('Name is required')).toBeTruthy()
    expect(api.createProject).not.toHaveBeenCalled()
  })

  it('edits a project with the current values prefilled', async () => {
    api.fetchProjects.mockResolvedValue(page([project(3, { name: 'Old name' })]))
    api.updateProject.mockResolvedValue(project(3, { name: 'New name' }))

    renderPage()
    await userEvent.click(await screen.findByRole('button', { name: 'Edit Old name' }))
    const name = screen.getByLabelText('Name') as HTMLInputElement
    expect(name.value).toBe('Old name')
    await userEvent.clear(name)
    await userEvent.type(name, 'New name')
    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }))

    expect(api.updateProject).toHaveBeenCalledWith(3, expect.objectContaining({ name: 'New name' }))
    expect(await screen.findByText('Project “New name” updated.')).toBeTruthy()
  })

  it('asks for confirmation before deleting', async () => {
    api.fetchProjects
      .mockResolvedValueOnce(page([project(4, { name: 'Doomed', towerCount: 2 })]))
      .mockResolvedValueOnce(page([]))
    api.deleteProject.mockResolvedValue()

    renderPage()
    await userEvent.click(await screen.findByRole('button', { name: 'Delete Doomed' }))
    expect(screen.getByText(/and its 2 towers will be permanently deleted/)).toBeTruthy()
    expect(api.deleteProject).not.toHaveBeenCalled()

    await userEvent.click(screen.getByRole('button', { name: 'Delete project' }))

    expect(api.deleteProject).toHaveBeenCalledWith(4)
    expect(await screen.findByText('Project “Doomed” deleted.')).toBeTruthy()
    expect(await screen.findByText('No projects yet')).toBeTruthy()
  })
})
