import { useState } from 'react'
import { Link } from 'react-router'
import { toApiError } from '../api/apiError'
import Alert from '../components/Alert/Alert'
import Button from '../components/Button/Button'
import ConfirmDialog from '../components/ConfirmDialog/ConfirmDialog'
import ProjectFormModal from '../features/projects/ProjectFormModal'
import { formatAreaSize, formatDate, pluralize } from '../features/projects/format'
import { deleteProject } from '../features/projects/projectsApi'
import type { Project } from '../features/projects/types'
import { useProjects } from '../features/projects/useProjects'
import './ProjectsPage.css'

/** undefined = closed, null = creating a new project, Project = editing it. */
type FormTarget = Project | null | undefined

export default function ProjectsPage() {
  const [page, setPage] = useState(0)
  const { status, data, error, reload } = useProjects(page)
  const [formTarget, setFormTarget] = useState<FormTarget>(undefined)
  const [toDelete, setToDelete] = useState<Project | null>(null)
  const [deleting, setDeleting] = useState(false)
  const [deleteError, setDeleteError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  const projects = data?.content ?? []
  const isFirstLoad = status === 'loading' && !data

  function handleSaved(saved: Project, wasNew: boolean) {
    setFormTarget(undefined)
    setNotice(wasNew ? `Project “${saved.name}” created.` : `Project “${saved.name}” updated.`)
    // New projects appear at the top of page 1 (newest first)
    if (wasNew && page !== 0) setPage(0)
    else reload()
  }

  async function handleDelete() {
    if (!toDelete) return
    setDeleting(true)
    setDeleteError(null)
    try {
      await deleteProject(toDelete.id)
      setNotice(`Project “${toDelete.name}” deleted.`)
      setToDelete(null)
      // If the last item of a later page was deleted, go back one page
      if (projects.length === 1 && page > 0) setPage(page - 1)
      else reload()
    } catch (err) {
      setDeleteError(toApiError(err).message)
    } finally {
      setDeleting(false)
    }
  }

  return (
    <main className="page page--scroll">
      <div className="projects">
        <header className="projects__header">
          <div>
            <h1 className="projects__title">Projects</h1>
            <p className="projects__subtitle">
              Each project is an area where you plan tower placement.
            </p>
          </div>
          <Button onClick={() => setFormTarget(null)}>New project</Button>
        </header>

        {notice && (
          <div className="projects__notice">
            <Alert variant="success">{notice}</Alert>
          </div>
        )}

        {status === 'error' && (
          <div className="projects__error">
            <Alert>{error}</Alert>
            <Button variant="secondary" onClick={reload}>
              Try again
            </Button>
          </div>
        )}

        {isFirstLoad && (
          <ul className="projects__grid" aria-busy="true" aria-label="Loading projects">
            {[0, 1, 2].map((i) => (
              <li key={i} className="project-card project-card--skeleton" />
            ))}
          </ul>
        )}

        {status === 'success' && projects.length === 0 && (
          <section className="projects__empty">
            <img src="/favicon.svg" alt="" width={48} height={48} />
            <h2>No projects yet</h2>
            <p>Create your first project to start placing towers on the map.</p>
            <Button onClick={() => setFormTarget(null)}>Create your first project</Button>
          </section>
        )}

        {projects.length > 0 && (
          <ul className="projects__grid" aria-busy={status === 'loading'}>
            {projects.map((project) => (
              <li key={project.id} className="project-card">
                <h2 className="project-card__name">
                  <Link to={`/projects/${project.id}`}>{project.name}</Link>
                </h2>
                {project.description && (
                  <p className="project-card__description">{project.description}</p>
                )}
                <dl className="project-card__facts">
                  <div>
                    <dt>Towers</dt>
                    <dd>{pluralize(project.towerCount, 'tower')}</dd>
                  </div>
                  <div>
                    <dt>Area</dt>
                    <dd>{formatAreaSize(project)}</dd>
                  </div>
                  <div>
                    <dt>Updated</dt>
                    <dd>{formatDate(project.updatedAt)}</dd>
                  </div>
                </dl>
                <div className="project-card__actions">
                  <Link className="button button--primary" to={`/projects/${project.id}`}>
                    Open map
                  </Link>
                  <Button
                    variant="secondary"
                    onClick={() => setFormTarget(project)}
                    aria-label={`Edit ${project.name}`}
                  >
                    Edit
                  </Button>
                  <Button
                    variant="secondary"
                    className="button--danger-outline"
                    onClick={() => {
                      setDeleteError(null)
                      setToDelete(project)
                    }}
                    aria-label={`Delete ${project.name}`}
                  >
                    Delete
                  </Button>
                </div>
              </li>
            ))}
          </ul>
        )}

        {data && data.totalPages > 1 && (
          <nav className="projects__pagination" aria-label="Pagination">
            <Button
              variant="secondary"
              onClick={() => setPage(page - 1)}
              disabled={page === 0 || status === 'loading'}
            >
              Previous
            </Button>
            <span>
              Page {data.page + 1} of {data.totalPages}
            </span>
            <Button
              variant="secondary"
              onClick={() => setPage(page + 1)}
              disabled={page >= data.totalPages - 1 || status === 'loading'}
            >
              Next
            </Button>
          </nav>
        )}
      </div>

      {formTarget !== undefined && (
        <ProjectFormModal
          key={formTarget?.id ?? 'new'}
          project={formTarget}
          onClose={() => setFormTarget(undefined)}
          onSaved={(saved) => handleSaved(saved, formTarget === null)}
        />
      )}

      <ConfirmDialog
        open={toDelete !== null}
        title="Delete project?"
        confirmLabel="Delete project"
        busyLabel="Deleting…"
        busy={deleting}
        error={deleteError}
        danger
        onConfirm={handleDelete}
        onCancel={() => setToDelete(null)}
      >
        <p>
          “{toDelete?.name}” and its {pluralize(toDelete?.towerCount ?? 0, 'tower')} will be
          permanently deleted. This cannot be undone.
        </p>
      </ConfirmDialog>
    </main>
  )
}
