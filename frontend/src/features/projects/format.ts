/** Display helpers for projects. */

const KM_PER_DEGREE_LAT = 111.32

/** Approximate width × height of a project area in km (longitude degrees shrink towards the poles). */
export function areaSizeKm(area: {
  minLat: number
  minLng: number
  maxLat: number
  maxLng: number
}) {
  const midLatRadians = (((area.minLat + area.maxLat) / 2) * Math.PI) / 180
  const heightKm = (area.maxLat - area.minLat) * KM_PER_DEGREE_LAT
  const widthKm = (area.maxLng - area.minLng) * KM_PER_DEGREE_LAT * Math.cos(midLatRadians)
  return { widthKm, heightKm }
}

export function formatAreaSize(area: {
  minLat: number
  minLng: number
  maxLat: number
  maxLng: number
}): string {
  const { widthKm, heightKm } = areaSizeKm(area)
  return `${widthKm.toFixed(1)} × ${heightKm.toFixed(1)} km`
}

const dateFormat = new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium' })

export function formatDate(iso: string): string {
  return dateFormat.format(new Date(iso))
}

export function pluralize(count: number, singular: string, plural = `${singular}s`): string {
  return `${count} ${count === 1 ? singular : plural}`
}
