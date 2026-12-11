import type { Plan, Proposal } from '../models/plan';
import { approveDemo, getDemoScenario, requestDemo } from '../api/planApi';
import { useResource } from './useResource';
import { usePlanWrite } from './usePlanWrite';

export function useDemoController(plan: Plan, refresh: () => void) {
  const scenario = useResource(plan.isSample ? `demo:${plan.id}:${plan.version}` : null, signal => getDemoScenario(plan, signal));
  const write = usePlanWrite();
  async function request(ack: boolean) {
    if (scenario.data?.enabled && await write.execute(signal => requestDemo(plan, scenario.data!, ack, signal))) refresh();
  }
  async function approve(proposal: Proposal, ack: boolean) {
    if (await write.execute(signal => approveDemo(plan, proposal, ack, signal))) refresh();
  }
  return { scenario, write, request, approve };
}
