import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'
import { fileURLToPath, URL } from 'node:url'

// Element Plus 按需自动引入：仅在模板用到 el-* 组件 / El* API 的文件中注入 import，
// C 端仍走全局注册的 Vant4，二者互不污染；element-plus 单独打 chunk 隔离 B 端体积。
export default defineConfig({
  plugins: [
    vue(),
    AutoImport({ resolvers: [ElementPlusResolver()] }),
    Components({ resolvers: [ElementPlusResolver()] })
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    proxy: {
      // 开发环境把 /api 代理到后端 Spring Boot（端口由 pom 写死为 28020）
      '/api': {
        target: 'http://localhost:28020',
        changeOrigin: true
      },
      // 上传图片静态资源由后端 WebMvcConfig 映射到 ./upload/，dev 与 prod 同源访问 /files/**
      '/files': {
        target: 'http://localhost:28020',
        changeOrigin: true
      }
    }
  },
  build: {
    rollupOptions: {
      output: {
        // B 端 UI 库单独分包，避免拖累 C 端首屏
        manualChunks(id) {
          if (id.includes('element-plus')) return 'element-plus'
        }
      }
    }
  }
})
