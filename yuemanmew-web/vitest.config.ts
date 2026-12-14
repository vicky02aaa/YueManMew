import { fileURLToPath, URL } from 'node:url';
import { defineConfig, type Plugin } from 'vitest/config';
import vue from '@vitejs/plugin-vue';

/** Vitest 配置：复用 Vite 别名，jsdom 环境，仅收集 src 下的 *.spec.ts。 */
export default defineConfig({
  // vitest 2.x 内置 vite 5 类型；项目使用 vite 6，运行时兼容，此处显式桥接插件类型。
  plugins: [vue() as unknown as Plugin],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  test: {
    environment: 'jsdom',
    include: ['src/**/*.spec.ts'],
    // Windows 下并行 worker 会争用 Vitest 的临时模块缓存目录，顺序执行避免 EPERM。
    fileParallelism: false,
    clearMocks: true,
    restoreMocks: true,
  },
});
