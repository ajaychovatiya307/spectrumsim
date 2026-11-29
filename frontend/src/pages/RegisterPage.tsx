import { useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { toApiError } from '../api/apiError'
import Alert from '../components/Alert/Alert'
import Button from '../components/Button/Button'
import TextField from '../components/TextField/TextField'
import { useAuth } from '../context/useAuth'
import AuthCard from '../features/auth/AuthCard'
import { focusFirstInvalidField } from '../features/auth/focusFirstInvalidField'
import { useValidatedForm } from '../features/auth/useValidatedForm'
import {
  NAME_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  validateRegister,
  type RegisterValues,
} from '../features/auth/validation'

const INITIAL_VALUES: RegisterValues = { name: '', email: '', password: '', confirmPassword: '' }

export default function RegisterPage() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const formRef = useRef<HTMLFormElement>(null)
  const form = useValidatedForm(INITIAL_VALUES, validateRegister)
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFormError(null)
    if (!form.validateForSubmit()) {
      focusFirstInvalidField(formRef.current)
      return
    }
    setSubmitting(true)
    try {
      await register({
        name: form.values.name.trim(),
        email: form.values.email.trim(),
        password: form.values.password,
      })
      navigate('/', { replace: true })
    } catch (error) {
      const apiError = toApiError(error)
      if (apiError.status === 409) {
        // Show "email already exists" right on the email field
        form.setServerError('email', apiError.message)
        focusFirstInvalidField(formRef.current)
      } else {
        setFormError(apiError.message)
      }
      setSubmitting(false)
    }
  }

  return (
    <AuthCard
      title="Create your account"
      subtitle="Start planning tower rollouts in minutes."
      footer={
        <>
          Already have an account? <Link to="/login">Sign in</Link>
        </>
      }
    >
      <form ref={formRef} className="auth-form" onSubmit={handleSubmit} noValidate>
        {formError && <Alert>{formError}</Alert>}
        <TextField
          label="Full name"
          name="name"
          autoComplete="name"
          autoFocus
          maxLength={NAME_MAX_LENGTH}
          value={form.values.name}
          onChange={(e) => form.setField('name', e.target.value)}
          onBlur={() => form.markTouched('name')}
          error={form.errorFor('name')}
        />
        <TextField
          label="Email"
          type="email"
          name="email"
          autoComplete="email"
          inputMode="email"
          value={form.values.email}
          onChange={(e) => form.setField('email', e.target.value)}
          onBlur={() => form.markTouched('email')}
          error={form.errorFor('email')}
        />
        <TextField
          label="Password"
          type="password"
          name="password"
          autoComplete="new-password"
          revealable
          hint={`At least ${PASSWORD_MIN_LENGTH} characters, with a letter and a digit.`}
          value={form.values.password}
          onChange={(e) => form.setField('password', e.target.value)}
          onBlur={() => form.markTouched('password')}
          error={form.errorFor('password')}
        />
        <TextField
          label="Confirm password"
          type="password"
          name="confirmPassword"
          autoComplete="new-password"
          revealable
          value={form.values.confirmPassword}
          onChange={(e) => form.setField('confirmPassword', e.target.value)}
          onBlur={() => form.markTouched('confirmPassword')}
          error={form.errorFor('confirmPassword')}
        />
        <Button type="submit" fullWidth loading={submitting} loadingText="Creating account…">
          Create account
        </Button>
      </form>
    </AuthCard>
  )
}
