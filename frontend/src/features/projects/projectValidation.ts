import type { FieldErrors } from '../auth/validation'
import type { Project, ProjectRequest } from './types'

/** Form values are strings (what the inputs hold); they are converted to numbers on submit. */
export interface ProjectFormValues {
  name: string
  description: string
  minLat: string
  minLng: string
  maxLat: string
  maxLng: string
}

export const PROJECT_NAME_MAX_LENGTH = 100
export const PROJECT_DESCRIPTION_MAX_LENGTH = 1000
/** Same limit as the backend: keeps coverage calculations at a sensible size. */
export const MAX_SPAN_DEGREES = 2

/** A ~22 km x 22 km area around Trivandrum city centre, used as the starting point for new projects. */
export const DEFAULT_PROJECT_AREA = {
  minLat: '8.42',
  minLng: '76.84',
  maxLat: '8.62',
  maxLng: '77.04',
}

export function emptyProjectForm(): ProjectFormValues {
  return { name: '', description: '', ...DEFAULT_PROJECT_AREA }
}

export function projectToForm(project: Project): ProjectFormValues {
  return {
    name: project.name,
    description: project.description ?? '',
    minLat: String(project.minLat),
    minLng: String(project.minLng),
    maxLat: String(project.maxLat),
    maxLng: String(project.maxLng),
  }
}

function parseCoordinate(value: string, min: number, max: number, label: string) {
  const trimmed = value.trim()
  if (!trimmed) return { error: `${label} is required` }
  const number = Number(trimmed)
  if (!Number.isFinite(number)) return { error: `${label} must be a number` }
  if (number < min || number > max) return { error: `${label} must be between ${min} and ${max}` }
  return { value: number }
}

export function validateProjectForm(values: ProjectFormValues): FieldErrors<ProjectFormValues> {
  const errors: FieldErrors<ProjectFormValues> = {}
  const name = values.name.trim()
  if (!name) errors.name = 'Name is required'
  else if (name.length > PROJECT_NAME_MAX_LENGTH) {
    errors.name = `Name must be at most ${PROJECT_NAME_MAX_LENGTH} characters`
  }
  if (values.description.length > PROJECT_DESCRIPTION_MAX_LENGTH) {
    errors.description = `Description must be at most ${PROJECT_DESCRIPTION_MAX_LENGTH} characters`
  }

  const minLat = parseCoordinate(values.minLat, -90, 90, 'South latitude')
  const maxLat = parseCoordinate(values.maxLat, -90, 90, 'North latitude')
  const minLng = parseCoordinate(values.minLng, -180, 180, 'West longitude')
  const maxLng = parseCoordinate(values.maxLng, -180, 180, 'East longitude')
  if (minLat.error) errors.minLat = minLat.error
  if (maxLat.error) errors.maxLat = maxLat.error
  if (minLng.error) errors.minLng = minLng.error
  if (maxLng.error) errors.maxLng = maxLng.error

  // Cross-field rules only when both numbers are valid
  if (minLat.value !== undefined && maxLat.value !== undefined) {
    if (minLat.value >= maxLat.value) errors.maxLat = 'North latitude must be greater than south'
    else if (maxLat.value - minLat.value > MAX_SPAN_DEGREES) {
      errors.maxLat = `The area can be at most ${MAX_SPAN_DEGREES}° tall (about 220 km)`
    }
  }
  if (minLng.value !== undefined && maxLng.value !== undefined) {
    if (minLng.value >= maxLng.value) errors.maxLng = 'East longitude must be greater than west'
    else if (maxLng.value - minLng.value > MAX_SPAN_DEGREES) {
      errors.maxLng = `The area can be at most ${MAX_SPAN_DEGREES}° wide (about 220 km)`
    }
  }
  return errors
}

/** Converts valid form values into the API request. Call only after validation passed. */
export function formToRequest(values: ProjectFormValues): ProjectRequest {
  const description = values.description.trim()
  return {
    name: values.name.trim(),
    description: description || null,
    minLat: Number(values.minLat),
    minLng: Number(values.minLng),
    maxLat: Number(values.maxLat),
    maxLng: Number(values.maxLng),
  }
}
