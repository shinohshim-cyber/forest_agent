import baseFactory from './vite.config';
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { personalPlaces } from './src/utils/personalDemo';

function inside(parent: string, child: string) {
  const relative = path.relative(parent, child);
  return !!relative && !relative.startsWith('..') && !path.isAbsolute(relative);
}

// Personal, loopback-only manual demo. This boundary does not enable public authentication.
export default (environment: Parameters<typeof baseFactory>[0]) => {
  if (process.env.FOREST_PERSONAL_DEMO !== 'verified-session') throw new Error('PERSONAL_LAUNCHER_REQUIRED');
  const root = fs.realpathSync(fileURLToPath(new URL('..', import.meta.url)));
  const stateRoot = fs.realpathSync(path.join(root, '.runtime/personal-demo'));
  const state = fs.realpathSync(process.env.FOREST_PERSONAL_STATE_DIR || '');
  if (!inside(root, stateRoot) || !inside(stateRoot, state) || !/^[a-f0-9]{32}$/.test(path.basename(state))) {
    throw new Error('PERSONAL_STATE_PATH_REJECTED');
  }
  const claim = path.join(state, 'chat.claim');
  const base = baseFactory(environment);
  return {
    ...base,
    envDir: false,
    define: { ...base.define, __FOREST_PERSONAL_DEMO__: 'true', 'import.meta.env.VITE_API_BASE_URL': JSON.stringify('/api') },
    server: { ...base.server, host: '127.0.0.1', port: 5173, strictPort: true, proxy: undefined },
    plugins: [...(base.plugins || []), {
      name: 'forest-personal-demo',
      configureServer(server: import('vite').ViteDevServer) {
        server.middlewares.use('/api', (request, response) => {
          const url = new URL(request.url || '/', 'http://127.0.0.1');
          const reject = (status: number, code: string, message: string) => {
            if (response.writableEnded) return;
            response.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' });
            response.end(JSON.stringify({ code, message, requestId: null }));
          };
          const forward = (method: 'GET' | 'POST', body?: Buffer) => {
            const upstream = http.request({ hostname: '127.0.0.1', port: 18081,
              path: '/api' + request.url, method, timeout: method === 'POST' ? 115000 : 10000,
              headers: body ? { 'Content-Type': 'application/json', 'Content-Length': body.length } : {},
            }, reply => {
              response.writeHead(reply.statusCode || 502, reply.headers);
              reply.pipe(response);
            });
            upstream.on('timeout', () => upstream.destroy());
            upstream.on('error', () => {
              if (response.headersSent) { response.destroy(); return; }
              reject(502, 'PERSONAL_UPSTREAM_UNAVAILABLE', '서버 연결을 확인해주세요. 요청은 자동 재전송하지 않습니다.');
            });
            response.on('close', () => upstream.destroy());
            upstream.end(body);
          };
          const basic = ['/health', '/health/ai', '/monitoring/status', '/forests'].includes(url.pathname)
            || /^\/forests\/[1-9]\d*(\/saved-environment)?$/.test(url.pathname);
          const history = url.pathname === '/ai/sessions' || /^\/ai\/sessions\/[1-9]\d*\/messages$/.test(url.pathname);
          const modes = url.searchParams.getAll('isSample');
          const actualMode = modes.length === 0 || modes.length === 1 && modes[0] === 'false';
          if (request.method === 'GET' && (basic || history) && actualMode) {
            forward('GET'); return;
          }
          if (request.method !== 'POST' || url.pathname !== '/ai/chat') {
            reject(403, 'PERSONAL_DEMO_BLOCKED', '이 시연은 저장 자료 조회와 지정된 실제 장소 조회 한 번만 지원합니다.'); return;
          }
          if (fs.existsSync(claim)) {
            reject(429, 'PERSONAL_DEMO_LIMIT', '이번 시연의 AI 조회 한 번을 사용했습니다. 실패한 요청도 자동 재전송하지 않습니다.'); return;
          }
          let bytes = 0;
          const chunks: Buffer[] = [];
          request.setTimeout(10000, () => reject(408, 'PERSONAL_INPUT_TIMEOUT', '요청 입력 시간이 초과되었습니다.'));
          request.on('error', () => reject(400, 'PERSONAL_INPUT_INVALID', '요청 입력을 확인해주세요.'));
          request.on('data', (chunk: Buffer) => {
            bytes += chunk.length;
            if (bytes > 8192) { reject(413, 'PERSONAL_INPUT_TOO_LARGE', '요청 입력이 너무 큽니다.'); return; }
            if (!response.writableEnded) chunks.push(chunk);
          });
          request.on('end', () => {
            if (response.writableEnded) return;
            request.setTimeout(0);
            let input: unknown;
            try { input = JSON.parse(Buffer.concat(chunks).toString('utf8')); }
            catch { reject(400, 'PERSONAL_INPUT_INVALID', '올바른 요청 형식을 확인해주세요.'); return; }
            const lookup = personalPlaces.find(place => input && typeof input === 'object'
              && place.message === (input as { message?: unknown }).message);
            if (!input || typeof input !== 'object' || Array.isArray(input)
              || Object.keys(input).some(key => !['message', 'isSample'].includes(key))
              || !lookup || (input as { isSample?: unknown }).isSample !== false) {
              reject(400, 'PERSONAL_REQUEST_OUT_OF_SCOPE', '실제 자료 모드에서 준비된 세 장소 중 하나를 선택해 새 대화로 전송해주세요.'); return;
            }
            try { fs.writeFileSync(claim, JSON.stringify({ consumedAt: new Date().toISOString() }) + '\n', { flag: 'wx' }); }
            catch (error) {
              if ((error as NodeJS.ErrnoException).code === 'EEXIST') {
                reject(429, 'PERSONAL_DEMO_LIMIT', '이번 시연의 AI 조회 한 번을 사용했습니다.');
              } else reject(503, 'PERSONAL_CLAIM_UNAVAILABLE', '시연 요청 상태를 확인할 수 없습니다.');
              return;
            }
            // Atomic claim survives Vite reload/restart within the same launcher session.
            forward('POST', Buffer.from(JSON.stringify({ message: lookup.message, isSample: false })));
          });
        });
      },
    }],
  };
};
