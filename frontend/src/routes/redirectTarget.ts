/**
 * Where to send a user after logging in: the page they originally asked for (stored by ProtectedRoute
 * in the navigation state), or the map.
 * Only same-site paths are accepted ("/projects/1"), never "//evil.example" or full URLs, so the
 * redirect cannot be abused to send users to another website (open redirect).
 */
export function redirectTarget(state: unknown): string {
  const from = (state as { from?: unknown } | null)?.from
  return typeof from === 'string' && from.startsWith('/') && !from.startsWith('//') ? from : '/'
}
