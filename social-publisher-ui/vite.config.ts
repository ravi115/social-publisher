import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// In the container Caddy serves the build and proxies the API, so both are one origin.
export default defineConfig({
  plugins: [react()],
  server: { proxy: { '/social-publisher': process.env.API_URL ?? 'http://localhost:8080' } },
})
