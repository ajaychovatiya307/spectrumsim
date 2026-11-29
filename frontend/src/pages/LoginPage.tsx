import { useRef, useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { toApiError } from '../api/apiError'
import Alert from '../components/Alert/Alert'
import Button from '../components/Button/Button'
import TextField from '../components/TextField/TextField'
import { useAuth } from '../context/useAuth'
import AuthCard from '../features/auth/AuthCard'
import { focusFirstInvalidField } from '../features/auth/focusFirstInvalidField'
import { useValidatedForm } from '../features/auth/useValidatedForm'
import { validateLogin, type LoginValues } from '../features/auth/validation'

const INITIAL_VALUES: LoginValues = { email: '', password: '' }

/** Where to go after login: the page the user originally asked for, or the map. */
function redirectTarget(state: unknown): string {
  const from = (state as { from?: string } | null)?.from
  return from && from.startsWith('/') && !from.startsWith('//') ? from : '/'
}

export default function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const formRef = useRef<HTMLFormElement>(null)
  const form = useValidatedForm(INITIAL_VALUES, validateLogin)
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
      await login({ email: form.values.email.trim(), password: form.values.password })
      navigate(redirectTarget(location.state), { replace: true })
    } catch (error) {
      // 401 → "Invalid email or password", 429 → "try again in N seconds", network → "cannot reach"
      setFormError(toApiError(error).message)
      setSubmitting(false)
    }
  }

  return (
    <AuthCard
      title="Sign in"
      subtitle="Plan 5G towers and see coverage on the map."
      footer={
        <>
          No account yet? <Link to="/register">Create one</Link>
        </>
      }
    >
      <form ref={formRef} className="auth-form" onSubmit={handleSubmit} noValidate>
        {formError && <Alert>{formError}</Alert>}
        <TextField
          label="Email"
          type="email"
          name="email"
          autoComplete="email"
          inputMode="email"
          autoFocus
          value={form.values.email}
          onChange={(e) => form.setField('email', e.target.value)}
          onBlur={() => form.markTouched('email')}
          error={form.errorFor('email')}
        />
        <TextField
          label="Password"
          type="password"
          name="password"
          autoComplete="current-password"
          revealable
          value={form.values.password}
          onChange={(e) => form.setField('password', e.target.value)}
          onBlur={() => form.markTouched('password')}
          error={form.errorFor('password')}
        />
        <Button type="submit" fullWidth loading={submitting} loadingText="Signing in…">
          Sign in
        </Button>
      </form>
    </AuthCard>
  )
}
