import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';
import { readFileSync } from 'node:fs';

const cert = process.env.VITALEVE_TLS_CERT;
const key = process.env.VITALEVE_TLS_KEY;

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5174,
    https: cert && key ? { cert: readFileSync(cert), key: readFileSync(key) } : undefined,
    proxy: {
      '/painel': { target: 'http://localhost:8091', changeOrigin: true },
      '/actuator': { target: 'http://localhost:8091', changeOrigin: true }
    }
  }
});
