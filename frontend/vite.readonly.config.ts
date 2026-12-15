import baseFactory from './vite.config';
import http from 'node:http';

// Development-only boundary. Spring receives no supplier keys or freshness policy.
export default (environment: Parameters<typeof baseFactory>[0]) => {
  if (process.env.FOREST_READONLY_DEMO !== 'verified-session') throw new Error('READONLY_LAUNCHER_REQUIRED');
  const base = baseFactory(environment);
  return {
    ...base,
    envDir: false,
    define: { ...base.define, 'import.meta.env.VITE_API_BASE_URL': JSON.stringify('/api') },
    server: { ...base.server, proxy: undefined },
    plugins: [...(base.plugins || []), {
      name: 'forest-readonly-demo',
      configureServer(server: import('vite').ViteDevServer) {
        server.middlewares.use('/api', (request, response) => {
          const url = new URL(request.url || '/', 'http://127.0.0.1');
          const basic = ['/health', '/health/ai', '/monitoring/status', '/forests'].includes(url.pathname)
            || /^\/forests\/[1-9]\d*$/.test(url.pathname);
          const liveUnavailable = /^\/forests\/(1|2|3)\/(forecast|analysis)$/.test(url.pathname)
            && url.searchParams.get('isSample') === 'false';
          const saved = /^\/forests\/[1-9]\d*\/saved-environment$/.test(url.pathname);
          if (request.method !== 'GET' || (!basic && !liveUnavailable && !saved)) {
            response.writeHead(403, { 'Content-Type': 'application/json; charset=utf-8' });
            response.end(JSON.stringify({ code: 'READONLY_DEMO_BLOCKED',
              message: '읽기 시연에서는 환경 수집·샘플 분석·AI·일정 변경 요청을 차단합니다.', requestId: null }));
            return;
          }
          const upstream = http.request({ hostname: '127.0.0.1', port: 18081,
            path: '/api' + request.url, method: 'GET', timeout: 10000 }, reply => {
            response.writeHead(reply.statusCode || 502, reply.headers);
            reply.pipe(response);
          });
          upstream.on('timeout', () => upstream.destroy());
          upstream.on('error', () => {
            if (response.headersSent) { response.destroy(); return; }
            response.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' });
            response.end(JSON.stringify({ code: 'READONLY_UPSTREAM_UNAVAILABLE', message: '읽기 서버 연결을 확인해주세요.' }));
          });
          response.on('close', () => upstream.destroy());
          upstream.end();
        });
      },
    }],
  };
};
