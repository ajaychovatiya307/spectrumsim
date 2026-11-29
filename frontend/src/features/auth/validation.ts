/**
 * Client-side form validation. Mirrors the backend rules (RegisterRequest / LoginRequest) so users get
 * instant feedback; the backend still validates everything again.
 */

export interface LoginValues {
  email: string
  password: string
}

export interface RegisterValues {
  name: string
  email: string
  password: string
  confirmPassword: string
}

/** Field name → error message. A field without an entry is valid. */
export type FieldErrors<T> = Partial<Record<keyof T, string>>

export const NAME_MAX_LENGTH = 100
export const EMAIL_MAX_LENGTH = 255
export const PASSWORD_MIN_LENGTH = 8
/** BCrypt (backend) only uses the first 72 bytes of a password. */
export const PASSWORD_MAX_BYTES = 72

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

function validateEmail(email: string): string | undefined {
  const value = email.trim()
  if (!value) return 'Email is required'
  if (value.length > EMAIL_MAX_LENGTH) return `Email must be at most ${EMAIL_MAX_LENGTH} characters`
  if (!EMAIL_PATTERN.test(value)) return 'Enter a valid email address, e.g. name@example.com'
  return undefined
}

/** Password rules shown to the user while registering. */
export function validateNewPassword(password: string): string | undefined {
  if (!password) return 'Password is required'
  if (password.length < PASSWORD_MIN_LENGTH) {
    return `Password must be at least ${PASSWORD_MIN_LENGTH} characters`
  }
  if (new TextEncoder().encode(password).length > PASSWORD_MAX_BYTES) {
    return 'Password is too long'
  }
  if (!/[A-Za-z]/.test(password) || !/\d/.test(password)) {
    return 'Password must contain at least one letter and one digit'
  }
  return undefined
}

/** Keeps only the fields that have an error. */
function compact<T>(errors: FieldErrors<T>): FieldErrors<T> {
  return Object.fromEntries(
    Object.entries(errors).filter(([, message]) => message !== undefined),
  ) as FieldErrors<T>
}

export function validateLogin(values: LoginValues): FieldErrors<LoginValues> {
  return compact<LoginValues>({
    email: validateEmail(values.email),
    // At login only "present" is checked: password rules are not revealed here
    password: values.password ? undefined : 'Password is required',
  })
}

export function validateRegister(values: RegisterValues): FieldErrors<RegisterValues> {
  const name = values.name.trim()
  return compact<RegisterValues>({
    name: !name
      ? 'Name is required'
      : name.length > NAME_MAX_LENGTH
        ? `Name must be at most ${NAME_MAX_LENGTH} characters`
        : undefined,
    email: validateEmail(values.email),
    password: validateNewPassword(values.password),
    confirmPassword: !values.confirmPassword
      ? 'Please confirm your password'
      : values.confirmPassword !== values.password
        ? 'Passwords do not match'
        : undefined,
  })
}

export function hasErrors<T>(errors: FieldErrors<T>): boolean {
  return Object.keys(errors).length > 0
}
