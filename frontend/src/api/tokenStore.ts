/**
 * Where the JWTs live in the browser.
 *
 * - Access token: in memory only (a module variable). Scripts injected into the page (XSS) cannot read it
 *   from storage, and it is gone when the tab closes. It is short-lived (15 min) anyway.
 * - Refresh token: in localStorage, so a page reload or a new tab can silently log the user back in.
 *
 * Trade-off: an XSS attack could still read the refresh token. The stronger alternative is an httpOnly
 * cookie set by the backend; our API returns tokens in the JSON body, so this is the practical choice.
 * Keeping XSS out (React escaping, no dangerouslySetInnerHTML, strict CSP in production) is the main defence.
 */

export const REFRESH_TOKEN_KEY = 'spectrumsim.refreshToken'

export interface Tokens {
  accessToken: string
  refreshToken: string
}

let accessToken: string | null = null

/** Called whenever the tokens are cleared because the session ended (logout or failed refresh). */
type SessionEndedListener = () => void
const sessionEndedListeners = new Set<SessionEndedListener>()

// Storage can be unavailable (private mode, blocked site data): never let that crash the app
function readStorage(): string | null {
  try {
    return localStorage.getItem(REFRESH_TOKEN_KEY)
  } catch {
    return null
  }
}

function writeStorage(value: string | null): void {
  try {
    if (value === null) {
      localStorage.removeItem(REFRESH_TOKEN_KEY)
    } else {
      localStorage.setItem(REFRESH_TOKEN_KEY, value)
    }
  } catch {
    // Without storage the user simply has to log in again after a reload
  }
}

export const tokenStore = {
  getAccessToken(): string | null {
    return accessToken
  },

  getRefreshToken(): string | null {
    return readStorage()
  },

  setTokens(tokens: Tokens): void {
    accessToken = tokens.accessToken
    writeStorage(tokens.refreshToken)
  },

  /** Removes both tokens. `notify: true` tells listeners (the AuthProvider) that the user is now logged out. */
  clear({ notify = false }: { notify?: boolean } = {}): void {
    accessToken = null
    writeStorage(null)
    if (notify) {
      sessionEndedListeners.forEach((listener) => listener())
    }
  },

  /** Returns an unsubscribe function. */
  onSessionEnded(listener: SessionEndedListener): () => void {
    sessionEndedListeners.add(listener)
    return () => {
      sessionEndedListeners.delete(listener)
    }
  },
}
