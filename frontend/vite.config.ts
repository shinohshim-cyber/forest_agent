import { defineConfig, loadEnv } from 'vite';
import { fileURLToPath } from 'node:url';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig(({ mode }) => {
  const keyName = 'VITE_KAKAO_MAP_JS_KEY';
  const frontendEnv = loadEnv(mode, fileURLToPath(new URL('.', import.meta.url)), keyName);
  const projectEnv = loadEnv(mode, fileURLToPath(new URL('..', import.meta.url)), keyName);
  const mapKey = frontendEnv[keyName]?.trim() || projectEnv[keyName]?.trim() || '';
  return {
    define: { 'import.meta.env.VITE_KAKAO_MAP_JS_KEY': JSON.stringify(mapKey) },
    plugins: [react(), tailwindcss()],
    server: {
      host: '127.0.0.1',
      port: 5173,
      strictPort: true,
      proxy: { '/api': 'http://127.0.0.1:8080' },
    },
    preview: { host: '127.0.0.1' },
  };
});
