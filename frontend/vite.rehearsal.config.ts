import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

// An offline UI rehearsal. No fixtures or upstream proxy are installed.
export default defineConfig({
  envDir: false,
  envPrefix: '__FOREST_REHEARSAL_UNUSED_',
  define: {
    'import.meta.env.VITE_API_BASE_URL': JSON.stringify('/api'),
    'import.meta.env.VITE_KAKAO_MAP_JS_KEY': JSON.stringify(''),
  },
  plugins: [react(), tailwindcss(), {
    name: 'forest-offline-rehearsal',
    configureServer(server) {
      server.middlewares.use((request, response, next) => {
        const path = new URL(request.url || '/', 'http://127.0.0.1').pathname;
        if (path === '/__demo/status' && request.method === 'GET') {
          response.setHeader('Content-Type', 'application/json; charset=utf-8');
          response.end(JSON.stringify({
            mode: 'FRONTEND_ONLY_OFFLINE',
            sessionId: process.env.FOREST_DEMO_SESSION_ID || null,
            backendForwarding: false,
            monitoringRuntime: 'NOT_STARTED',
          }));
          return;
        }
        if (path === '/api' || path.startsWith('/api/') || path === '/internal' || path.startsWith('/internal/')) {
          response.statusCode = 503;
          response.setHeader('Content-Type', 'application/json; charset=utf-8');
          response.end(JSON.stringify({
            code: 'OFFLINE_REHEARSAL',
            message: '오프라인 화면 확인 중입니다. 서버 연결·자료 조회·저장은 수행하지 않습니다.',
            requestId: null,
            details: null,
          }));
          return;
        }
        next();
      });
    },
  }],
  server: { host: '127.0.0.1', port: 5173, strictPort: true, proxy: undefined },
});
