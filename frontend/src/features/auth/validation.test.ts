import { describe, expect, it } from 'vitest'
import { hasErrors, validateLogin, validateNewPassword, validateRegister } from './validation'

const validRegistration = {
  name: 'Asha Nair',
  email: 'asha@example.com',
  password: 'Planner2026',
  confirmPassword: 'Planner2026',
}

describe('validateLogin', () => {
  it('accepts a valid email and any non-empty password', () => {
    expect(validateLogin({ email: ' asha@example.com ', password: 'x' })).toEqual({})
  })

  it('requires both fields', () => {
    expect(validateLogin({ email: '', password: '' })).toEqual({
      email: 'Email is required',
      password: 'Password is required',
    })
  })

  it('rejects malformed emails', () => {
    expect(validateLogin({ email: 'asha@', password: 'x' }).email).toMatch(/valid email/)
    expect(validateLogin({ email: 'asha example.com', password: 'x' }).email).toMatch(/valid email/)
  })
})

describe('validateNewPassword', () => {
  it.each([
    ['', 'Password is required'],
    ['Abc123', 'Password must be at least 8 characters'],
    ['onlyletters', 'Password must contain at least one letter and one digit'],
    ['12345678', 'Password must contain at least one letter and one digit'],
  ])('rejects %j', (password, message) => {
    expect(validateNewPassword(password)).toBe(message)
  })

  it('accepts 8+ characters with a letter and a digit', () => {
    expect(validateNewPassword('Planner2026')).toBeUndefined()
  })

  it('counts bytes, not characters, for the 72-byte BCrypt limit', () => {
    expect(validateNewPassword('a1' + 'x'.repeat(70))).toBeUndefined() // 72 bytes
    expect(validateNewPassword('a1' + 'x'.repeat(71))).toBe('Password is too long') // 73 bytes
    // 40 characters, but "é" takes 2 bytes each → 2 + 76 = 78 bytes
    expect(validateNewPassword('a1' + 'é'.repeat(38))).toBe('Password is too long')
  })
})

describe('validateRegister', () => {
  it('accepts a complete valid form', () => {
    expect(hasErrors(validateRegister(validRegistration))).toBe(false)
  })

  it('reports every problem at once', () => {
    const errors = validateRegister({
      name: '  ',
      email: 'bad',
      password: 'short',
      confirmPassword: '',
    })

    expect(Object.keys(errors).sort()).toEqual(['confirmPassword', 'email', 'name', 'password'])
  })

  it('requires the confirmation to match', () => {
    expect(validateRegister({ ...validRegistration, confirmPassword: 'Planner2027' })).toEqual({
      confirmPassword: 'Passwords do not match',
    })
  })

  it('limits the name to 100 characters', () => {
    expect(validateRegister({ ...validRegistration, name: 'x'.repeat(101) }).name).toMatch(
      /at most 100/,
    )
  })
})
