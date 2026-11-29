import { httpClient } from '../../api/httpClient'
import type { AuthResponse, LoginRequest, RegisterRequest, User } from './types'

export async function loginRequest(credentials: LoginRequest): Promise<AuthResponse> {
  const response = await httpClient.post<AuthResponse>('/auth/login', credentials)
  return response.data
}

export async function registerRequest(data: RegisterRequest): Promise<AuthResponse> {
  const response = await httpClient.post<AuthResponse>('/auth/register', data)
  return response.data
}

export async function refreshRequest(refreshToken: string): Promise<AuthResponse> {
  const response = await httpClient.post<AuthResponse>('/auth/refresh', { refreshToken })
  return response.data
}

export async function fetchCurrentUser(): Promise<User> {
  const response = await httpClient.get<User>('/auth/me')
  return response.data
}
