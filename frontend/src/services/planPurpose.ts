import type { Plan, Preferences, TrialPreferences } from '../models/plan';
import { PLAN_POLICY, TRIAL_PLAN_POLICY } from '../models/plan';

export function isObservationTrial(plan: Plan): boolean { return plan.purpose === 'OBSERVATION_TRIAL'; }
export function ordinaryPlanOnly(plan: Plan): void {
  validatePlanPurpose(plan);
  if (isObservationTrial(plan)) throw new Error('관측 시험 일정은 일반 수정·수동 평가·제안 처리 대상이 아닙니다.');
}
export function ordinaryPreferences(plan: Plan): Preferences {
  ordinaryPlanOnly(plan);
  if (plan.preferences.policyVersion !== PLAN_POLICY) throw new Error('일반 일정 정책을 확인해주세요.');
  return plan.preferences;
}
export function validatePlanPurpose(plan: Plan): void {
  if (plan.purpose === 'VISIT_PLAN' && plan.storagePolicyVersion === PLAN_POLICY && plan.preferences.policyVersion === PLAN_POLICY
    && plan.trialReference === null && !('purpose' in plan.preferences) && !('trialReference' in plan.preferences)) return;
  const p = plan.preferences as TrialPreferences;
  const keys = ['departureArea', 'startDate', 'endDate', 'transportType', 'maxTravelMinutes', 'preferredTime', 'avoidRain',
    'profile', 'policyVersion', 'purpose', 'trialReference', 'acknowledgedUnconfirmed'];
  const start = Date.parse(plan.startAt), end = Date.parse(plan.endAt);
  if (!isObservationTrial(plan) || plan.storagePolicyVersion !== TRIAL_PLAN_POLICY || p.policyVersion !== TRIAL_PLAN_POLICY
    || p.purpose !== 'OBSERVATION_TRIAL' || p.acknowledgedUnconfirmed !== true || p.profile !== 'BALANCED'
    || Object.keys(p).length !== keys.length || !Object.keys(p).every(key => keys.includes(key))
    || !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(p.trialReference)
    || plan.trialReference !== p.trialReference || plan.isSample || plan.sessionId !== null || plan.visitScoreId !== null
    || plan.lastEvaluatedAt !== null || plan.safetyStatus !== 'UNKNOWN' || !['SCHEDULED', 'CANCELLED'].includes(plan.status)
    || !Number.isFinite(start) || end - start !== 3600000 || start % 3600000 !== 0
    || ['departureArea', 'endDate', 'transportType', 'maxTravelMinutes', 'preferredTime', 'avoidRain'].some(key => p[key as keyof TrialPreferences] !== null)
    || p.startDate !== new Date(start + 9 * 3600000).toISOString().slice(0, 10)) throw new Error('관측 시험 목적·정책·참조를 확인할 수 없습니다.');
}
