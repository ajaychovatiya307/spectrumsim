import type { ReactNode } from 'react'
import Alert from '../Alert/Alert'
import Button from '../Button/Button'
import Modal from '../Modal/Modal'

interface ConfirmDialogProps {
  open: boolean
  title: string
  children: ReactNode
  confirmLabel: string
  /** Shown on the confirm button while the action runs. */
  busyLabel?: string
  busy?: boolean
  error?: string | null
  danger?: boolean
  onConfirm: () => void
  onCancel: () => void
}

/** "Are you sure?" dialog for destructive actions such as delete. */
export default function ConfirmDialog({
  open,
  title,
  children,
  confirmLabel,
  busyLabel,
  busy = false,
  error,
  danger = false,
  onConfirm,
  onCancel,
}: ConfirmDialogProps) {
  return (
    <Modal
      open={open}
      title={title}
      onClose={busy ? () => {} : onCancel}
      footer={
        <>
          <Button variant="secondary" onClick={onCancel} disabled={busy}>
            Cancel
          </Button>
          <Button
            className={danger ? 'button--danger' : undefined}
            onClick={onConfirm}
            loading={busy}
            loadingText={busyLabel}
          >
            {confirmLabel}
          </Button>
        </>
      }
    >
      {error && <Alert>{error}</Alert>}
      <div className="confirm-dialog__message">{children}</div>
    </Modal>
  )
}
