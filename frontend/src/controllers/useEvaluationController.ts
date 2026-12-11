import { useState } from 'react';
import type { Plan, Proposal, PlanReplanning } from '../models/plan';
import { evaluatePlan, getEvaluation, rejectProposal, requestReplanning } from '../api/planApi';
import { useResource } from './useResource';
import { usePlanWrite } from './usePlanWrite';

export function useEvaluationController(plan: Plan) {
  const summary = useResource(`evaluation:${plan.id}:${plan.version}:${plan.isSample}`, signal => getEvaluation(plan, signal));
  const write = usePlanWrite();
  const [reused, setReused] = useState(false);
  const [replanning, setReplanning] = useState<PlanReplanning | null>(null);
  async function evaluate(ack: boolean) {
    setReplanning(null);
    const result = await write.execute(signal => evaluatePlan(plan, ack, signal));
    if (result) { setReused(!!result.value.reused); summary.refresh(); }
  }
  async function replan(ack: boolean) {
    setReplanning(null);
    const result = await write.execute(signal => requestReplanning(plan, ack, signal));
    if (result) { setReplanning(result.value); setReused(!!result.value.evaluation.reused); summary.refresh(); }
  }
  return { summary, write, reused, evaluate, replanning, replan };
}
export function useRejectController(plan: Plan, refresh: () => void) {
  const write = usePlanWrite();
  async function reject(proposal: Proposal) {
    if (await write.execute(signal => rejectProposal(plan, proposal, signal))) refresh();
  }
  return { ...write, reject };
}
