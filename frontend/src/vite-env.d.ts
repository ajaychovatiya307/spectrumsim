/// <reference types="vite/client" />

/** Type-safe access to our environment variables via import.meta.env. */
interface ImportMetaEnv {
  /** Backend origin, e.g. http://localhost:8080 */
  readonly VITE_API_BASE_URL?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
