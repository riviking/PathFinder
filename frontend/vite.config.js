import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api/notices': 'http://localhost:8082',
      '/api/categories': 'http://localhost:8082',
      '/api/flyers': 'http://localhost:8082',
      '/api': 'http://localhost:8081',
    },
  },
})