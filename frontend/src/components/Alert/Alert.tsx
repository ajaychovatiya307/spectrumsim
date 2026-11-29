import type { ReactNode } from 'react'
import './Alert.css'

interface AlertProps {
  variant?: 'error' | 'success' | 'info'
  children: ReactNode
}

/** Message box. Errors use role="alert" so screen readers announce them immediately. */
export default function Alert({ variant = 'error', children }: AlertProps) {
  return (
    <div className={`alert alert--${variant}`} role={variant === 'error' ? 'alert' : 'status'}>
      {children}
    </div>
  )
}
