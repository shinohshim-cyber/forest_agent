import { useEffect, useRef, useState } from 'react';
import { cancelPlan, savePlan } from '../api/planApi';
import type { Plan, PlanDraft } from '../models/plan';

export function usePlanWrite() {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<Error | null>(null);
  const active = useRef<AbortController | null>(null);
  const alive = useRef(true);
  useEffect(() => { alive.current = true; return () => { alive.current = false; active.current?.abort(); }; }, []);
  async function run<T>(request: (signal: AbortSignal) => Promise<T>): Promise<{ value: T } | null> {
    if (active.current) return null;
    const controller = new AbortController(); active.current = controller;
    setPending(true); setError(null);
    try {
      const result = await request(controller.signal);
      return alive.current && !controller.signal.aborted ? { value: result } : null;
    } catch (value) {
      if (alive.current && !controller.signal.aborted) setError(value instanceof Error ? value : new Error('저장 결과를 확인할 수 없습니다.'));
      return null;
    } finally {
      if (alive.current) setPending(false);
      active.current = null;
    }
  }
  return { pending, error, execute: run, save: (draft: PlanDraft, ack: boolean, plan?: Plan) => run(signal => savePlan(draft, ack, signal, plan)), cancel: (plan: Plan) => run(signal => cancelPlan(plan, signal)) };
}
