import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// Vite runs this file in Node; this is the one Node global it reads (no @types/node needed).
declare const process: { env: Record<string, string | undefined> };

// In development every API call goes to the API gateway on :8888 (GATEWAY_URL overrides it), which routes
// /api/v1/identity/** to the identity service. The proxy makes calls same-origin, so the browser needs no CORS.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': process.env.GATEWAY_URL ?? 'http://localhost:8888',
    },
  },
  test: {
    environment: 'node',
  },
});
