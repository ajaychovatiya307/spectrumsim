import { Link, useParams } from 'react-router'
import Alert from '../components/Alert/Alert'
import Button from '../components/Button/Button'
import FullPageSpinner from '../components/FullPageSpinner/FullPageSpinner'
import ProjectMap from '../features/map/ProjectMap'
import { useProjectMapData } from '../features/map/useProjectMapData'
import { pluralize } from '../features/projects/format'
import './ProjectMapPage.css'

export default function ProjectMapPage() {
  const params = useParams()
  const projectId = Number(params.id)
  const { state, reload } = useProjectMapData(projectId)

  if (!Number.isInteger(projectId) || projectId <= 0) {
    return (
      <ProjectProblem title="Project not found" message="This link does not point to a project." />
    )
  }
  if (state.status === 'loading') {
    return (
      <main className="page page--full">
        <FullPageSpinner label="Loading project…" />
      </main>
    )
  }
  if (state.status === 'error') {
    const { status, message } = state.error
    if (status === 404) {
      return <ProjectProblem title="Project not found" message="It may have been deleted." />
    }
    if (status === 403) {
      return <ProjectProblem title="No access" message="This project belongs to another account." />
    }
    return <ProjectProblem title="Could not load the project" message={message} onRetry={reload} />
  }

  const { project, towers } = state
  return (
    <main className="page page--full project-page">
      <header className="project-page__header">
        <Link to="/projects" className="project-page__back">
          ← Projects
        </Link>
        <h1 className="project-page__title">{project.name}</h1>
        <span className="project-page__meta">{pluralize(towers.length, 'tower')}</span>
      </header>
      <div className="project-page__map">
        <ProjectMap key={project.id} project={project} towers={towers} />
      </div>
    </main>
  )
}

function ProjectProblem({
  title,
  message,
  onRetry,
}: {
  title: string
  message: string
  onRetry?: () => void
}) {
  return (
    <main className="page page--scroll">
      <section className="project-problem">
        <h1>{title}</h1>
        <Alert variant={onRetry ? 'error' : 'info'}>{message}</Alert>
        <div className="project-problem__actions">
          {onRetry && <Button onClick={onRetry}>Try again</Button>}
          <Link to="/projects">Back to projects</Link>
        </div>
      </section>
    </main>
  )
}
