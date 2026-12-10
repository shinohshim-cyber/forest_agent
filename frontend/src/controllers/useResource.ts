import { useEffect, useRef, useState } from 'react';

export function useResource<T>(key: string | null, load: (signal: AbortSignal) => Promise<T>) {
  const loader = useRef(load);
  loader.current = load;
  const [reload, setReload] = useState(0);
  const [state, setState] = useState<{ key: string | null; data: T | null; error: Error | null; loading: boolean }>({ key: null, data: null, error: null, loading: false });
  useEffect(() => {
    const controller = new AbortController();
    if (key === null) { setState({ key, data: null, error: null, loading: false }); return; }
    setState({ key, data: null, error: null, loading: true });
    const request = loader.current;
    Promise.resolve().then(() => request(controller.signal)).then(
      data => { if (!controller.signal.aborted) setState({ key, data, error: null, loading: false }); },
      error => { if (!controller.signal.aborted) setState({ key, data: null, error: error instanceof Error ? error : new Error('요청을 확인할 수 없습니다.'), loading: false }); },
    );
    return () => controller.abort();
  }, [key, reload]);
  return { ...(state.key === key ? state : { data: null, error: null, loading: key !== null }), refresh: () => setReload(n => n + 1) };
}
