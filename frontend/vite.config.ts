import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// In development the backend runs on :8080 with context path /identity (BACKEND_URL overrides it).
// The proxy makes API calls same-origin, so the browser needs no CORS.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/identity': process.env.BACKEND_URL ?? 'http://localhost:8080',
    },
  },
  test: {
    environment: 'node',
  },
});
