/** Money and tower value formatting (Indian rupees, Indian digit grouping: 35,00,000). */

const inrFull = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  maximumFractionDigits: 0,
})

const inrCompact = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  notation: 'compact',
  maximumFractionDigits: 1,
})

/** ₹35,00,000 */
export function formatInr(amount: number): string {
  return inrFull.format(amount)
}

/** ₹35L / ₹1.2Cr — short form for tight spaces */
export function formatInrCompact(amount: number): string {
  return inrCompact.format(amount)
}

export function formatRange(km: number): string {
  return km < 1 ? `${Math.round(km * 1000)} m` : `${km} km`
}

export function formatFrequency(mhz: number): string {
  return mhz >= 1000 ? `${mhz / 1000} GHz` : `${mhz} MHz`
}
