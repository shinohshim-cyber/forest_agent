import { useState } from 'react';
import { listPlans, getPlan, getProposals } from '../api/planApi';
import type { PlanStatus } from '../models/plan';
import { useApp } from './AppContext';
import { useResource } from './useResource';

export function usePlansController() {
  const { sample } = useApp();
  const [status, updateStatus] = useState<PlanStatus | ''>('');
  const [page, setPage] = useState(0);
  const list = useResource(`plans:${sample}:${status}:${page}`, signal => listPlans(sample, status, page, signal));
  return { list, status, setStatus: (v: PlanStatus | '') => { updateStatus(v); setPage(0); }, page, setPage };
}
export function usePlanDetailController(id: string) {
  const { sample } = useApp();
  const plan = useResource(`plan:${sample}:${id}`, signal => getPlan(id, sample, signal));
  const proposals = useResource(plan.data ? `proposals:${sample}:${id}:${plan.data.version}` : null, signal => getProposals(id, sample, signal));
  return { plan, proposals };
}
