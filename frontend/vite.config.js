import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  base: '/console/',
  plugins: [react()],
  server: { allowedHosts: true, proxy: { '/api': { target: process.env.LEDGER_API_ORIGIN || 'http://127.0.0.1:8080', changeOrigin: true }, '/openapi.yaml': { target: process.env.LEDGER_API_ORIGIN || 'http://127.0.0.1:8080', changeOrigin: true } } },
  build: { outDir: 'dist' },
});
