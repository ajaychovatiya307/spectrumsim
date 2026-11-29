import { useId, useState, type InputHTMLAttributes } from 'react'
import './TextField.css'

interface TextFieldProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'id'> {
  label: string
  /** Shown below the input; also marks the input as invalid for screen readers. */
  error?: string
  /** Short help text shown below the input when there is no error. */
  hint?: string
  /** For password inputs: adds a "Show / Hide" button. */
  revealable?: boolean
}

/** Labelled input with accessible error and hint messages. */
export default function TextField({
  label,
  error,
  hint,
  revealable = false,
  type = 'text',
  className,
  ...inputProps
}: TextFieldProps) {
  const id = useId()
  const [revealed, setRevealed] = useState(false)
  const messageId = `${id}-message`
  const message = error ?? hint

  return (
    <div className={`text-field ${error ? 'text-field--invalid' : ''} ${className ?? ''}`.trim()}>
      <label htmlFor={id} className="text-field__label">
        {label}
      </label>
      <div className="text-field__control">
        <input
          id={id}
          type={revealable && revealed ? 'text' : type}
          className="text-field__input"
          aria-invalid={error ? true : undefined}
          aria-describedby={message ? messageId : undefined}
          {...inputProps}
        />
        {revealable && (
          <button
            type="button"
            className="text-field__reveal"
            onClick={() => setRevealed((value) => !value)}
            aria-label={revealed ? 'Hide password' : 'Show password'}
            aria-pressed={revealed}
          >
            {revealed ? 'Hide' : 'Show'}
          </button>
        )}
      </div>
      {message && (
        <p id={messageId} className={error ? 'text-field__error' : 'text-field__hint'}>
          {message}
        </p>
      )}
    </div>
  )
}
