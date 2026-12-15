import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const sharedProxy = {
  '/api': {
    target: 'http://localhost:8080',
    changeOrigin: true
  }
};

export default defineConfig({
  plugins: [react()],
  server: {
    host: true,
    port: 5173,
    allowedHosts: true,
    proxy: sharedProxy
  },
  preview: {
    host: true,
    port: 4173,
    allowedHosts: true,
    proxy: sharedProxy
  }
});
