/// <reference types="vitest" />
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import path from 'path'

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [react()],
  // 只使用 index.html 作为入口，排除测试 HTML 文件
  build: {
    rollupOptions: {
      input: path.resolve(__dirname, 'index.html'),
    },
  },
  // 排除测试文件
  optimizeDeps: {
    exclude: ['test-*.html'],
  },
  server: {
    port: 3000,
    open: '/index.html',
    proxy: {
      // 开发环境统一通过 Gateway，避免绕过鉴权和审计链路
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        timeout: 120000,  // LLM等长耗时请求需要更长代理超时
      },
    },
  },
  test: {
    globals: true,
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    css: {
      modules: {
        classNameStrategy: 'non-scoped',
      },
    },
    include: ['src/**/*.{test,spec}.{js,ts,jsx,tsx}'],
    exclude: ['node_modules', 'dist'],
    coverage: {
      reporter: ['text', 'json', 'html'],
      exclude: [
        'node_modules/',
        'src/test/',
        '**/*.d.ts',
        '**/*.config.*',
        '**/dist/**',
        '**/__tests__/**',
      ],
    },
    // Suppress CSS errors in jsdom
    onConsoleLog: (log) => {
      if (log.includes('Could not parse CSS stylesheet')) {
        return false
      }
      return true
    },
  },
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },
})
