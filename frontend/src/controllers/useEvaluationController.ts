import { useState } from 'react';
import type { Plan, Proposal } from '../models/plan';
import { evaluatePlan, getEvaluation, rejectProposal } from '../api/planApi';
import { useResource } from './useResource';
import { usePlanWrite } from './usePlanWrite';

export function useEvaluationController(plan: Plan) {
  const summary = useResource(`evaluation:${plan.id}:${plan.version}:${plan.isSample}`, signal => getEvaluation(plan, signal));
  const write = usePlanWrite();
  const [reused, setReused] = useState(false);
  async function evaluate(ack: boolean) {
    const result = await write.execute(signal => evaluatePlan(plan, ack, signal));
    if (result) { setReused(!!result.value.reused); summary.refresh(); }
  }
  return { summary, write, reused, evaluate };
}
export function useRejectController(plan: Plan, refresh: () => void) {
  const write = usePlanWrite();
  async function reject(proposal: Proposal) {
    if (await write.execute(signal => rejectProposal(plan, proposal, signal))) refresh();
  }
  return { ...write, reject };
}
