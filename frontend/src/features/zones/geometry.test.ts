import { describe, expect, it } from 'vitest'
import { boundsFromCorners, centerOf, clampToArea, isInside } from './geometry'

const PROJECT = { minLat: 8.42, minLng: 76.84, maxLat: 8.62, maxLng: 77.04 }

describe('zone geometry', () => {
  it('builds the same rectangle whichever way it was dragged', () => {
    const expected = { minLat: 8.45, minLng: 76.85, maxLat: 8.55, maxLng: 76.9 }

    expect(boundsFromCorners({ lat: 8.45, lng: 76.85 }, { lat: 8.55, lng: 76.9 })).toEqual(expected)
    expect(boundsFromCorners({ lat: 8.55, lng: 76.9 }, { lat: 8.45, lng: 76.85 })).toEqual(expected)
    expect(boundsFromCorners({ lat: 8.45, lng: 76.9 }, { lat: 8.55, lng: 76.85 })).toEqual(expected)
  })

  it('cuts a rectangle that sticks out of the project to the project area', () => {
    expect(clampToArea({ minLat: 8.3, minLng: 76.7, maxLat: 8.5, maxLng: 76.9 }, PROJECT)).toEqual({
      minLat: 8.42,
      minLng: 76.84,
      maxLat: 8.5,
      maxLng: 76.9,
    })
  })

  it('returns null for a rectangle completely outside the project', () => {
    expect(clampToArea({ minLat: 9, minLng: 76.9, maxLat: 9.1, maxLng: 77 }, PROJECT)).toBeNull()
  })

  it('rounds to 6 decimals', () => {
    expect(
      clampToArea({ minLat: 8.4512345678, minLng: 76.85, maxLat: 8.5, maxLng: 76.9 }, PROJECT)
        ?.minLat,
    ).toBe(8.451235)
  })

  it('treats the border as inside, like the backend', () => {
    const zone = { minLat: 8.44, minLng: 76.88, maxLat: 8.56, maxLng: 76.92 }

    expect(isInside(zone, 8.5, 76.92)).toBe(true)
    expect(isInside(zone, 8.5, 76.93)).toBe(false)
    expect(centerOf(zone)).toEqual([8.5, 76.9])
  })
})
