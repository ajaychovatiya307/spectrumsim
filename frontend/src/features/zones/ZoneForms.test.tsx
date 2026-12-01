import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { AxiosError, type AxiosResponse } from 'axios'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { NoBuildZone } from './types'
import { NewZoneForm, ZoneDetails } from './ZoneForms'

const ZONE: NoBuildZone = {
  id: 3,
  projectId: 7,
  name: 'Arabian Sea',
  minLat: 8.42,
  minLng: 76.84,
  maxLat: 8.62,
  maxLng: 76.9,
  createdAt: '2026-12-01T10:00:00Z',
  updatedAt: '2026-12-01T10:00:00Z',
}

function badRequest(message: string) {
  return new AxiosError('x', 'ERR_BAD_REQUEST', undefined, null, {
    status: 400,
    data: { status: 400, message },
    headers: {},
  } as AxiosResponse)
}

afterEach(cleanup)

describe('NewZoneForm', () => {
  it('saves the zone with the typed name', async () => {
    const onSave = vi.fn().mockResolvedValue(undefined)
    render(<NewZoneForm defaultName="No-build zone 1" onSave={onSave} onCancel={vi.fn()} />)

    const name = screen.getByRole('textbox', { name: 'Name' })
    await userEvent.clear(name)
    await userEvent.type(name, '  Arabian Sea ')
    await userEvent.click(screen.getByRole('button', { name: 'Save zone' }))

    expect(onSave).toHaveBeenCalledWith('Arabian Sea')
  })

  it('requires a name', async () => {
    const onSave = vi.fn()
    render(<NewZoneForm defaultName="" onSave={onSave} onCancel={vi.fn()} />)

    await userEvent.click(screen.getByRole('button', { name: 'Save zone' }))

    expect(screen.getByRole('alert').textContent).toBe('Name is required')
    expect(onSave).not.toHaveBeenCalled()
  })

  it('shows why the server refused the zone', async () => {
    const message = '1 tower(s) stand inside this no-build zone. Move or delete them first.'
    const onSave = vi.fn().mockRejectedValue(badRequest(message))
    render(<NewZoneForm defaultName="Sea" onSave={onSave} onCancel={vi.fn()} />)

    await userEvent.click(screen.getByRole('button', { name: 'Save zone' }))

    expect((await screen.findByRole('alert')).textContent).toBe(message)
    // The form stays usable so the user can cancel or try again
    expect(screen.getByRole('button', { name: 'Save zone' })).toHaveProperty('disabled', false)
  })
})

describe('ZoneDetails', () => {
  it('renames the zone', async () => {
    const onRename = vi.fn().mockResolvedValue(undefined)
    render(<ZoneDetails zone={ZONE} onRename={onRename} onDelete={vi.fn()} />)

    expect(screen.getByRole('heading', { name: 'Arabian Sea' })).toBeTruthy()
    await userEvent.click(screen.getByRole('button', { name: 'Rename' }))
    const name = screen.getByRole('textbox', { name: 'Name' })
    await userEvent.clear(name)
    await userEvent.type(name, 'Sea and beach')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(onRename).toHaveBeenCalledWith(ZONE, 'Sea and beach')
    expect(await screen.findByRole('button', { name: 'Rename' })).toBeTruthy() // back to view mode
  })

  it('asks for confirmation before deleting', async () => {
    const onDelete = vi.fn().mockResolvedValue(undefined)
    render(<ZoneDetails zone={ZONE} onRename={vi.fn()} onDelete={onDelete} />)

    await userEvent.click(screen.getByRole('button', { name: 'Delete zone' }))
    expect(onDelete).not.toHaveBeenCalled()
    expect(screen.getByText('Delete this zone?')).toBeTruthy()

    await userEvent.click(screen.getByRole('button', { name: 'Delete' }))
    expect(onDelete).toHaveBeenCalledWith(ZONE)
  })

  it('cancelling the delete keeps the zone', async () => {
    const onDelete = vi.fn()
    render(<ZoneDetails zone={ZONE} onRename={vi.fn()} onDelete={onDelete} />)

    await userEvent.click(screen.getByRole('button', { name: 'Delete zone' }))
    await userEvent.click(screen.getByRole('button', { name: 'Cancel' }))

    expect(onDelete).not.toHaveBeenCalled()
    expect(screen.queryByText('Delete this zone?')).toBeNull()
  })
})
