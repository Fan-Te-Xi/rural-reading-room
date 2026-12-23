import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const proxy = { '/api': { target: process.env.API_TARGET || 'http://127.0.0.1:8080' } }

export default defineConfig({
  plugins: [vue()],
  server: { proxy, host: '127.0.0.1', port: 5173, strictPort: true },
  preview: { proxy, host: '127.0.0.1', port: 4173, strictPort: true },
})
