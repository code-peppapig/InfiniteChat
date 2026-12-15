import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发期把 /api 代理到网关，避免浏览器跨域；换后端地址时改 proxy 的 target
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    host: true,
    proxy: {
      '/api': {
        target: 'http://localhost:10010',
        changeOrigin: true,
      },
    },
  },
})
