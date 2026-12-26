import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 浏览器只访问前端地址。开发服务器把 /api 转发到后端，IDEA 通过 API_TARGET 指定 18086 端口。
const proxy = { '/api': { target: process.env.API_TARGET || 'http://127.0.0.1:8080' } }

export default defineConfig({
  plugins: [vue()],
  server: { proxy, host: '127.0.0.1', port: 5173, strictPort: true },
  preview: { proxy, host: '127.0.0.1', port: 4173, strictPort: true },
})
