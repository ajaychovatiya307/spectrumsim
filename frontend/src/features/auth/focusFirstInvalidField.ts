/**
 * After a failed submit, move keyboard focus to the first invalid input so keyboard and screen reader
 * users land right on the problem. Runs on the next frame, after React has rendered the error state.
 */
export function focusFirstInvalidField(form: HTMLFormElement | null): void {
  requestAnimationFrame(() => {
    form?.querySelector<HTMLInputElement>('[aria-invalid="true"]')?.focus()
  })
}
