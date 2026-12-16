import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api/chat': 'http://localhost:8083',
      '/api/directory': 'http://localhost:8081',
      '/ws': { target: 'ws://localhost:8083', ws: true },
      '/api/notices': 'http://localhost:8082',
      '/api/admin/notices': 'http://localhost:8082',
      '/api/categories': 'http://localhost:8082',
      '/api/flyers': 'http://localhost:8082',
      '/api': 'http://localhost:8081',
    },
  },
})
