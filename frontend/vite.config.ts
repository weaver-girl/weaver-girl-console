import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The console talks to the backend on the same host; during development Vite proxies /api to it.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 18131,
    host: '127.0.0.1',
    proxy: {
      '/api': 'http://127.0.0.1:18130',
    },
  },
})
