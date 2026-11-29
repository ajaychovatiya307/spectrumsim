import { useCallback, useMemo, useState } from 'react'
import { hasErrors, type FieldErrors } from './validation'

/**
 * Small form helper:
 * - keeps the field values,
 * - validates on every change, but only SHOWS an error once the field was left (blur) or the form was
 *   submitted, so users are not shouted at while still typing,
 * - holds errors returned by the server for a field (e.g. "email already exists") until that field changes.
 */
export function useValidatedForm<T extends { [K in keyof T]: string }>(
  initialValues: T,
  validate: (values: T) => FieldErrors<T>,
) {
  const [values, setValues] = useState<T>(initialValues)
  const [touched, setTouched] = useState<Partial<Record<keyof T, boolean>>>({})
  const [submitted, setSubmitted] = useState(false)
  const [serverErrors, setServerErrors] = useState<FieldErrors<T>>({})

  const clientErrors = useMemo(() => validate(values), [validate, values])

  const setField = useCallback((field: keyof T, value: string) => {
    setValues((current) => ({ ...current, [field]: value }))
    setServerErrors((current) => ({ ...current, [field]: undefined }))
  }, [])

  const markTouched = useCallback((field: keyof T) => {
    setTouched((current) => ({ ...current, [field]: true }))
  }, [])

  /** Error to display for a field right now, if any. */
  const errorFor = (field: keyof T): string | undefined =>
    serverErrors[field] ?? (submitted || touched[field] ? clientErrors[field] : undefined)

  /** Call on submit: shows all errors and returns true when the form may be sent. */
  const validateForSubmit = (): boolean => {
    setSubmitted(true)
    return !hasErrors(clientErrors)
  }

  const setServerError = useCallback((field: keyof T, message: string) => {
    setServerErrors((current) => ({ ...current, [field]: message }))
  }, [])

  return { values, setField, markTouched, errorFor, validateForSubmit, setServerError }
}
