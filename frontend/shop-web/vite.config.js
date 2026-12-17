/// <reference types="vitest/config" />
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  // The port is part of the Keycloak client's redirect URIs (docker/keycloak/shop-realm.json)
  server: { port: 3000, strictPort: true },
  preview: { port: 3000, strictPort: true },
  // React, MUI, React Query and the OIDC client in the first chunk; pages are loaded on demand
  build: { chunkSizeWarningLimit: 800 },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.js'],
    css: false,
  },
});
