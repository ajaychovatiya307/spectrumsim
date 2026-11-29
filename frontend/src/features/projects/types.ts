/** Shapes of the backend project API (match the Java DTOs). */

export interface Project {
  id: number
  name: string
  description: string | null
  minLat: number
  minLng: number
  maxLat: number
  maxLng: number
  towerCount: number
  createdAt: string
  updatedAt: string
}

export interface ProjectRequest {
  name: string
  description: string | null
  minLat: number
  minLng: number
  maxLat: number
  maxLng: number
}

/** One page of a paginated list (backend PageResponse). */
export interface Page<T> {
  content: T[]
  /** Page number, starting at 0. */
  page: number
  size: number
  totalElements: number
  totalPages: number
}
