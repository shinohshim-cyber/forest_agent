import { useCallback, useEffect, useRef, useState } from 'react';
import { getAiHealth, getSpringHealth } from '../api/healthApi';
import type { AiHealth, SpringHealth } from '../models/health';

type HealthState<T> = { data: T | null; error: string | null };
const empty = { data: null, error: null };

export function useHealth() {
  const [spring, setSpring] = useState<HealthState<SpringHealth>>(empty);
  const [ai, setAi] = useState<HealthState<AiHealth>>(empty);
  const [loading, setLoading] = useState(false);
  const [checkedAt, setCheckedAt] = useState<string | null>(null);
  const current = useRef<AbortController | null>(null);

  const refresh = useCallback(async () => {
    current.current?.abort();
    const controller = new AbortController();
    current.current = controller;
    setLoading(true);
    setSpring(empty);
    setAi(empty);
    const results = await Promise.allSettled([
      getSpringHealth(controller.signal),
      getAiHealth(controller.signal),
    ]);
    if (controller.signal.aborted) return;
    const [springResult, aiResult] = results;
    setSpring(springResult.status === 'fulfilled'
      ? { data: springResult.value, error: null }
      : { data: null, error: springResult.reason instanceof Error ? springResult.reason.message : '조회 실패' });
    setAi(aiResult.status === 'fulfilled'
      ? { data: aiResult.value, error: null }
      : { data: null, error: aiResult.reason instanceof Error ? aiResult.reason.message : '조회 실패' });
    setCheckedAt(new Intl.DateTimeFormat('ko-KR', {
      timeZone: 'Asia/Seoul', dateStyle: 'medium', timeStyle: 'medium',
    }).format(new Date()));
    setLoading(false);
  }, []);

  useEffect(() => {
    void refresh();
    return () => current.current?.abort();
  }, [refresh]);

  return { spring, ai, loading, checkedAt, refresh };
}
