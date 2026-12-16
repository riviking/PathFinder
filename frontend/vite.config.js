import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api/chat': 'http://localhost:8082',
      '/api/directory': 'http://localhost:8081',
      '/ws': { target: 'ws://localhost:8082', ws: true },
      '/api/notices': 'http://localhost:8080',
      '/api/admin/notices': 'http://localhost:8080',
      '/api/categories': 'http://localhost:8080',
      '/api/flyers': 'http://localhost:8080',
      '/api': 'http://localhost:8081',
    },
  },
})
