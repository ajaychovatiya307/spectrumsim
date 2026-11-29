import { useRef, useState, type FormEvent } from 'react'
import { toApiError } from '../../api/apiError'
import Alert from '../../components/Alert/Alert'
import Button from '../../components/Button/Button'
import Modal from '../../components/Modal/Modal'
import TextField from '../../components/TextField/TextField'
import { focusFirstInvalidField } from '../auth/focusFirstInvalidField'
import { useValidatedForm } from '../auth/useValidatedForm'
import { createProject, updateProject } from './projectsApi'
import {
  PROJECT_NAME_MAX_LENGTH,
  emptyProjectForm,
  formToRequest,
  projectToForm,
  validateProjectForm,
  type ProjectFormValues,
} from './projectValidation'
import type { Project } from './types'
import './ProjectFormModal.css'

interface ProjectFormModalProps {
  /** null = create a new project; a project = edit it. */
  project: Project | null
  onClose: () => void
  onSaved: (project: Project) => void
}

const COORDINATE_FIELDS: { field: keyof ProjectFormValues; label: string; hint: string }[] = [
  { field: 'minLat', label: 'South latitude', hint: 'Bottom edge, e.g. 8.42' },
  { field: 'maxLat', label: 'North latitude', hint: 'Top edge, e.g. 8.62' },
  { field: 'minLng', label: 'West longitude', hint: 'Left edge, e.g. 76.84' },
  { field: 'maxLng', label: 'East longitude', hint: 'Right edge, e.g. 77.04' },
]

/** Create / edit form. Render it with a `key` so it starts fresh for each project. */
export default function ProjectFormModal({ project, onClose, onSaved }: ProjectFormModalProps) {
  const isEdit = project !== null
  const formRef = useRef<HTMLFormElement>(null)
  const form = useValidatedForm<ProjectFormValues>(
    project ? projectToForm(project) : emptyProjectForm(),
    validateProjectForm,
  )
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFormError(null)
    if (!form.validateForSubmit()) {
      focusFirstInvalidField(formRef.current)
      return
    }
    setSaving(true)
    try {
      const request = formToRequest(form.values)
      const saved = isEdit ? await updateProject(project.id, request) : await createProject(request)
      onSaved(saved)
    } catch (error) {
      // e.g. "2 tower(s) would be outside the new project area"
      setFormError(toApiError(error).message)
      setSaving(false)
    }
  }

  const fieldProps = (field: keyof ProjectFormValues) => ({
    name: field,
    value: form.values[field],
    onChange: (e: { target: { value: string } }) => form.setField(field, e.target.value),
    onBlur: () => form.markTouched(field),
    error: form.errorFor(field),
  })

  return (
    <Modal
      open
      title={isEdit ? 'Edit project' : 'New project'}
      onClose={saving ? () => {} : onClose}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={saving}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="project-form"
            loading={saving}
            loadingText={isEdit ? 'Saving…' : 'Creating…'}
          >
            {isEdit ? 'Save changes' : 'Create project'}
          </Button>
        </>
      }
    >
      <form
        id="project-form"
        ref={formRef}
        className="project-form"
        onSubmit={handleSubmit}
        noValidate
      >
        {formError && <Alert>{formError}</Alert>}
        <TextField
          label="Name"
          autoFocus
          maxLength={PROJECT_NAME_MAX_LENGTH}
          {...fieldProps('name')}
        />
        <TextField label="Description (optional)" {...fieldProps('description')} />
        <fieldset className="project-form__area">
          <legend>Project area</legend>
          <p className="project-form__hint">
            The rectangle in which towers can be placed (decimal degrees, max 2° × 2°).
          </p>
          <div className="project-form__grid">
            {COORDINATE_FIELDS.map(({ field, label, hint }) => (
              <TextField
                key={field}
                label={label}
                inputMode="decimal"
                hint={hint}
                {...fieldProps(field)}
              />
            ))}
          </div>
        </fieldset>
      </form>
    </Modal>
  )
}
