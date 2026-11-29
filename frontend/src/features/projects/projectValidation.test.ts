import { describe, expect, it } from 'vitest'
import { areaSizeKm } from './format'
import {
  emptyProjectForm,
  formToRequest,
  validateProjectForm,
  type ProjectFormValues,
} from './projectValidation'

const valid: ProjectFormValues = { ...emptyProjectForm(), name: 'Trivandrum' }

describe('validateProjectForm', () => {
  it('accepts the default Trivandrum area with a name', () => {
    expect(validateProjectForm(valid)).toEqual({})
  })

  it('requires a name and numeric coordinates', () => {
    const errors = validateProjectForm({ ...valid, name: ' ', minLat: '', maxLng: 'east' })

    expect(errors).toEqual({
      name: 'Name is required',
      minLat: 'South latitude is required',
      maxLng: 'East longitude must be a number',
    })
  })

  it('checks coordinate ranges', () => {
    expect(validateProjectForm({ ...valid, maxLat: '91' }).maxLat).toBe(
      'North latitude must be between -90 and 90',
    )
    expect(validateProjectForm({ ...valid, minLng: '-181' }).minLng).toBe(
      'West longitude must be between -180 and 180',
    )
  })

  it('requires north > south and east > west', () => {
    const errors = validateProjectForm({
      ...valid,
      minLat: '8.6',
      maxLat: '8.4',
      minLng: '77',
      maxLng: '77',
    })

    expect(errors.maxLat).toBe('North latitude must be greater than south')
    expect(errors.maxLng).toBe('East longitude must be greater than west')
  })

  it('limits the area to 2 x 2 degrees like the backend', () => {
    const errors = validateProjectForm({
      ...valid,
      minLat: '8',
      maxLat: '10.5',
      minLng: '74',
      maxLng: '77',
    })

    expect(errors.maxLat).toMatch(/at most 2° tall/)
    expect(errors.maxLng).toMatch(/at most 2° wide/)
  })
})

describe('formToRequest', () => {
  it('converts strings to numbers and blank descriptions to null', () => {
    expect(formToRequest({ ...valid, name: '  Plan A ', description: '   ' })).toEqual({
      name: 'Plan A',
      description: null,
      minLat: 8.42,
      minLng: 76.84,
      maxLat: 8.62,
      maxLng: 77.04,
    })
  })
})

describe('areaSizeKm', () => {
  it('converts degrees to kilometres, narrowing longitude away from the equator', () => {
    const { widthKm, heightKm } = areaSizeKm({
      minLat: 8.42,
      minLng: 76.84,
      maxLat: 8.62,
      maxLng: 77.04,
    })

    expect(heightKm).toBeCloseTo(22.3, 1)
    expect(widthKm).toBeCloseTo(22.0, 1) // cos(8.52°) ≈ 0.989
  })
})
