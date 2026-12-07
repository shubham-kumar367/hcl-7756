import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Every request starting with /api is forwarded to the API Gateway (port 8030),
// so the browser never talks to the gateway cross-origin and CORS is not needed in development.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': { target: 'http://localhost:8030', changeOrigin: true },
    },
  },
});
