import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  test: {
    // Browser-like globals (window, localStorage) for unit tests
    environment: 'jsdom',
    include: ['src/**/*.test.{ts,tsx}'],
    // Each test file starts with fresh mocks
    restoreMocks: true,
  },
})
