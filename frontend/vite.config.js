import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // Puerto fijo: es el que queda autorizado en Cognito (callback_urls) y en
    // el CORS del API Gateway. strictPort evita que Vite se cambie al 5174 y
    // el login falle con redirect_mismatch.
    port: 5173,
    strictPort: true,
  },
})
