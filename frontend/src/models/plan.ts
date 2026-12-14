import type { Conditions } from './domain';

export const PLAN_POLICY = 'plan-storage-v1';
export const TRIAL_PLAN_POLICY = 'plan-observation-trial-v1';
export type PlanStatus = 'SCHEDULED' | 'CANCELLED' | 'COMPLETED';
export type Preferences = Conditions & { policyVersion: typeof PLAN_POLICY };
export type TrialPreferences = Omit<Preferences, 'policyVersion' | 'profile'> & { policyVersion: typeof TRIAL_PLAN_POLICY; profile: 'BALANCED'; purpose: 'OBSERVATION_TRIAL'; trialReference: string; acknowledgedUnconfirmed: true };
export interface Plan {
  id: string; forestId: string; forestName: string; sessionId: string | null;
  startAt: string; endAt: string; status: PlanStatus; version: string; preferences: Preferences | TrialPreferences;
  visitScoreId: string | null; lastEvaluatedAt: string | null; createdAt: string; updatedAt: string;
  isSample: boolean; storagePolicyVersion: string | null; safetyStatus: string; purpose: 'VISIT_PLAN' | 'OBSERVATION_TRIAL'; trialReference: string | null;
}
export interface PlanDraft {
  forestId: string; forestName: string; startAt: string; endAt: string; preferences: Preferences;
  isSample: boolean; sessionId?: string; recommendationMessageId?: string; recommendationRank?: number;
}
export interface Proposal {
  id: string; planId: string; basePlanVersion: string; forestId: string; startAt: string; endAt: string; status: string; reason: string; createdAt: string; expiresAt: string; isSample: boolean;
  evidenceKind?: string | null; scenarioId?: string | null; proposalPolicyVersion?: string | null;
}
export interface PlanEvaluation {
  planId: string; planVersion: string; isSample: boolean; policyVersion: string;
  trigger?: 'AUTOMATIC' | 'MANUAL';
  status: 'UNKNOWN' | 'NOT_EVALUATED' | 'FAILED'; reason?: string; executionStatus?: string;
  evaluatedAt?: string; reused?: boolean; completeWeatherCoverage?: boolean; requiresReplan?: boolean;
}
export interface PlanReplanning {
  planId: string; planVersion: string; isSample: boolean; policyVersion: string;
  status: 'UNAVAILABLE'; reason: 'REPLAN_NOT_JUSTIFIED'; planWriteApplied: false;
  evaluation: PlanEvaluation;
}
export interface Notification {
  id: string; recommendationId: string; planId: string; title: string; message: string;
  createdAt: string; readAt: string | null; isSample: boolean;
  evidenceKind?: string | null; scenarioId?: string | null; proposalPolicyVersion?: string | null;
}
export interface DemoScenario {
  enabled: boolean; scenarioId?: string; evidenceKind?: string; proposalPolicyVersion?: string;
  alternativeStartAt?: string; alternativeEndAt?: string;
}
