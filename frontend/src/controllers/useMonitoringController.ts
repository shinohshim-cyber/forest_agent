import type { Plan } from '../models/plan';
import { getMonitoringStatus } from '../api/monitoringApi';
import { getAutomaticEvaluation } from '../api/planApi';
import { useResource } from './useResource';

export function useMonitoringController() {
  return useResource('monitoring-status', getMonitoringStatus);
}
export function useAutomaticEvaluation(plan: Plan) {
  return useResource(`automatic:${plan.id}:${plan.version}:${plan.isSample}`, signal => getAutomaticEvaluation(plan, signal));
}
