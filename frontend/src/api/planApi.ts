import { apiClient } from './apiClient';
import type { Page } from '../models/domain';
import type { Plan, PlanDraft, PlanStatus, Proposal, PlanEvaluation, PlanReplanning, DemoScenario } from '../models/plan';
import { idPath } from '../utils/format';
import { ordinaryPlanOnly, validatePlanPurpose } from '../services/planPurpose';

function check(plan: Plan, sample: boolean): Plan {
  idPath(plan.id); idPath(plan.forestId);
  if (plan.isSample !== sample || !/^(0|[1-9]\d{0,18})$/.test(plan.version)) throw new Error('일정의 모드 또는 버전을 확인할 수 없습니다.');
  validatePlanPurpose(plan);
  return plan;
}
export async function listPlans(sample: boolean, status: PlanStatus | '', page: number, signal: AbortSignal): Promise<Page<Plan>> {
  const data = (await apiClient.get<Page<Plan>>('/plans', { params: { isSample: sample, status: status || undefined, page, size: 20 }, signal })).data;
  data.items.forEach(p => check(p, sample));
  return data;
}
export async function getPlan(id: string, sample: boolean, signal: AbortSignal): Promise<Plan> {
  const data = check((await apiClient.get<Plan>(`/plans/${idPath(id)}`, { params: { isSample: sample }, signal })).data, sample);
  if (data.id !== id) throw new Error('일정 응답이 요청과 다릅니다.');
  return data;
}
export async function savePlan(draft: PlanDraft, acknowledgeSample: boolean, signal: AbortSignal, plan?: Plan): Promise<Plan> {
  if (plan) ordinaryPlanOnly(plan);
  const common = { forestId: draft.forestId, startAt: draft.startAt, endAt: draft.endAt, preferences: draft.preferences, isSample: draft.isSample, acknowledgeSample };
  const response = plan
    ? await apiClient.put<Plan>(`/plans/${idPath(plan.id)}`, { ...common, expectedVersion: plan.version }, { signal, timeout: 40_000 })
    : await apiClient.post<Plan>('/plans', { ...common, sessionId: draft.sessionId, recommendationMessageId: draft.recommendationMessageId, recommendationRank: draft.recommendationRank }, { signal, timeout: 40_000 });
  return check(response.data, draft.isSample);
}
export async function cancelPlan(plan: Plan, signal: AbortSignal): Promise<void> {
  await apiClient.delete(`/plans/${idPath(plan.id)}`, { params: { isSample: plan.isSample }, headers: { 'If-Match': `"${plan.version}"` }, signal });
}
export async function getProposals(id: string, sample: boolean, signal: AbortSignal): Promise<Proposal[]> {
  const data = (await apiClient.get<Proposal[]>(`/plans/${idPath(id)}/recommendations`, { params: { isSample: sample }, signal })).data;
  if (data.some(p => p.isSample !== sample || p.planId !== id)) throw new Error('제안의 모드 또는 일정 참조가 다릅니다.');
  return data;
}
function evaluation(data: PlanEvaluation, plan: Plan, automatic = false): PlanEvaluation {
  if (data.planId !== plan.id || data.planVersion !== plan.version || data.isSample !== plan.isSample
    || data.policyVersion !== (automatic ? 'monitor-auto-observe-v1' : 'monitor-observe-v1')
    || (automatic && data.trigger !== 'AUTOMATIC')
    || !['UNKNOWN', 'NOT_EVALUATED', 'FAILED'].includes(data.status)) throw new Error('평가의 일정·모드·버전을 확인할 수 없습니다.');
  if (automatic && plan.isSample && (data.status !== 'NOT_EVALUATED' || data.reason !== 'SAMPLE_EXCLUDED')) throw new Error('샘플의 자동 대상 제외를 확인할 수 없습니다.');
  return data;
}
export async function getAutomaticEvaluation(plan: Plan, signal: AbortSignal): Promise<PlanEvaluation> {
  return evaluation((await apiClient.get<PlanEvaluation>(`/plans/${idPath(plan.id)}/evaluation`, { params: { isSample: plan.isSample, source: 'automatic' }, signal })).data, plan, true);
}
export async function getEvaluation(plan: Plan, signal: AbortSignal): Promise<PlanEvaluation> {
  return evaluation((await apiClient.get<PlanEvaluation>(`/plans/${idPath(plan.id)}/evaluation`, { params: { isSample: plan.isSample }, signal })).data, plan);
}
export async function evaluatePlan(plan: Plan, ack: boolean, signal: AbortSignal): Promise<PlanEvaluation> {
  ordinaryPlanOnly(plan);
  return evaluation((await apiClient.post<PlanEvaluation>(`/plans/${idPath(plan.id)}/evaluate`, { isSample: plan.isSample, expectedVersion: plan.version, acknowledgeSampleEvaluation: ack }, { signal, timeout: 40_000 })).data, plan);
}
export async function rejectProposal(plan: Plan, proposal: Proposal, signal: AbortSignal): Promise<Proposal> {
  ordinaryPlanOnly(plan);
  const data = (await apiClient.post<Proposal>(`/plans/${idPath(plan.id)}/reject`, { proposalId: proposal.id, expectedVersion: plan.version, isSample: plan.isSample }, { signal })).data;
  if (data.id !== proposal.id || data.planId !== plan.id || data.isSample !== plan.isSample || data.status !== 'REJECTED') throw new Error('거절 결과의 참조를 확인할 수 없습니다.');
  return data;
}
export async function requestReplanning(plan: Plan, ack: boolean, signal: AbortSignal): Promise<PlanReplanning> {
  ordinaryPlanOnly(plan);
  const data = (await apiClient.post<PlanReplanning>(`/plans/${idPath(plan.id)}/replan`, { isSample: plan.isSample, expectedVersion: plan.version, acknowledgeSampleEvaluation: ack }, { signal, timeout: 40_000 })).data;
  if (data.planId !== plan.id || data.planVersion !== plan.version || data.isSample !== plan.isSample
    || data.policyVersion !== 'monitor-observe-v1' || data.status !== 'UNAVAILABLE'
    || data.reason !== 'REPLAN_NOT_JUSTIFIED' || data.planWriteApplied !== false) throw new Error('대안 요청의 결과·일정 참조를 확인할 수 없습니다.');
  const checked = evaluation(data.evaluation, plan);
  if (checked.status !== 'UNKNOWN' || checked.executionStatus !== 'SUCCESS' || checked.requiresReplan !== false) throw new Error('대안 요청의 평가 근거를 확인할 수 없습니다.');
  return data;
}
function demo(data: { evidenceKind?: string | null; scenarioId?: string | null; proposalPolicyVersion?: string | null }) {
  return data.evidenceKind === 'SYNTHETIC_SCENARIO' && data.scenarioId === 'sample-closure-20270710-v1' && data.proposalPolicyVersion === 'replan-sample-demo-v1';
}
export async function getDemoScenario(plan: Plan, signal: AbortSignal): Promise<DemoScenario> {
  const data = (await apiClient.get<DemoScenario>(`/plans/${idPath(plan.id)}/demo-scenario`, { params: { isSample: plan.isSample }, signal })).data;
  if (typeof data.enabled !== 'boolean' || (data.enabled && (!plan.isSample || !demo(data)))) throw new Error('가상 시나리오 설정을 확인할 수 없습니다.');
  return data;
}
export async function requestDemo(plan: Plan, scenario: DemoScenario, ack: boolean, signal: AbortSignal): Promise<Proposal> {
  ordinaryPlanOnly(plan);
  const data = (await apiClient.post<Proposal>(`/plans/${idPath(plan.id)}/demo-replan`, { scenarioId: scenario.scenarioId, expectedVersion: plan.version, isSample: plan.isSample, acknowledgeSyntheticScenario: ack }, { signal, timeout: 40_000 })).data;
  if (!demo(data) || !data.isSample || data.planId !== plan.id || data.basePlanVersion !== plan.version || data.status !== 'PENDING'
    || data.forestId !== plan.forestId || data.startAt !== scenario.alternativeStartAt || data.endAt !== scenario.alternativeEndAt) throw new Error('가상 제안의 참조를 확인할 수 없습니다.');
  return data;
}
export async function approveDemo(plan: Plan, proposal: Proposal, ack: boolean, signal: AbortSignal): Promise<Plan> {
  ordinaryPlanOnly(plan);
  const data = check((await apiClient.post<Plan>(`/plans/${idPath(plan.id)}/approve`, { proposalId: proposal.id, expectedVersion: plan.version, isSample: plan.isSample, acknowledgeApproval: true, acknowledgeSyntheticScenario: ack }, { signal, timeout: 40_000 })).data, plan.isSample);
  if (data.id !== plan.id || BigInt(data.version) !== BigInt(plan.version) + 1n || data.startAt !== proposal.startAt || data.endAt !== proposal.endAt
    || data.forestId !== plan.forestId || data.visitScoreId !== null || data.lastEvaluatedAt !== null || data.status !== 'SCHEDULED') throw new Error('승인 후 최신 일정을 다시 확인해주세요.');
  return data;
}
