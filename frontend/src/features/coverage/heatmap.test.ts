import { describe, expect, it } from 'vitest'
import { heatPointsByLevel, heatRadius, metersPerPixel } from './heatmap'
import type { CoverageCell } from './types'

const cell = (lat: number, level: CoverageCell['level']): CoverageCell => ({
  latitude: lat,
  longitude: 76.9,
  signalDbm: level === 'NONE' ? null : -80,
  level,
})

describe('heatPointsByLevel', () => {
  it('puts every cell into the layer of its level with full intensity', () => {
    const points = heatPointsByLevel([
      cell(8.1, 'STRONG'),
      cell(8.2, 'WEAK'),
      cell(8.3, 'NONE'),
      cell(8.4, 'STRONG'),
    ])

    expect(points.STRONG).toEqual([
      [8.1, 76.9, 1],
      [8.4, 76.9, 1],
    ])
    expect(points.WEAK).toEqual([[8.2, 76.9, 1]])
    expect(points.NONE).toEqual([[8.3, 76.9, 1]])
  })

  it('handles an empty grid', () => {
    expect(heatPointsByLevel([])).toEqual({ STRONG: [], WEAK: [], NONE: [] })
  })
})

describe('metersPerPixel', () => {
  it('matches the Web Mercator scale', () => {
    // Zoom 0 at the equator: the whole 40 075 km circumference is 256 px wide
    expect(metersPerPixel(0, 0)).toBeCloseTo(156_543.03, 1)
    // Each zoom level halves it
    expect(metersPerPixel(0, 1)).toBeCloseTo(78_271.52, 1)
    // Smaller away from the equator: cos(60°) = 0.5
    expect(metersPerPixel(60, 0)).toBeCloseTo(78_271.52, 1)
  })
})

describe('heatRadius', () => {
  it('scales the points with the cell size on screen', () => {
    // Trivandrum at zoom 12: ~38 m per pixel → a 200 m cell is ~5.3 px wide
    const zoomedOut = heatRadius(200, 8.5, 12)
    const zoomedIn = heatRadius(200, 8.5, 15)

    expect(zoomedOut.radius).toBeCloseTo(3.7, 1)
    expect(zoomedOut.blur).toBeCloseTo(2.6, 1)
    expect(zoomedIn.radius / zoomedOut.radius).toBeCloseTo(8, 5) // 3 zoom levels = 2³
  })

  it('never goes below one pixel', () => {
    expect(heatRadius(200, 8.5, 3)).toEqual({ radius: 1, blur: 1 })
  })
})
