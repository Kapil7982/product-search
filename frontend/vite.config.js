import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // The browser calls relative /api URLs; Vite forwards them to the Spring Boot API.
    proxy: { '/api': process.env.API_URL || 'http://localhost:8085' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: './src/setupTests.js',
  },
});
