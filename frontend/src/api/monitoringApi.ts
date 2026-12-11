import { apiClient } from './apiClient';
import type { MonitoringStatus } from '../models/monitoring';

export async function getMonitoringStatus(signal: AbortSignal): Promise<MonitoringStatus> {
  const data = (await apiClient.get<MonitoringStatus>('/monitoring/status', { signal })).data;
  if (typeof data.enabled !== 'boolean' || typeof data.executionAllowed !== 'boolean' || typeof data.timerRegistered !== 'boolean'
    || data.evaluationPolicyVersion !== 'monitor-auto-observe-v1' || typeof data.implementationStatus !== 'string'
    || (data.lastCycle !== null && (!data.lastCycle || typeof data.lastCycle.startedAt !== 'string'))) throw new Error('관측 실행 상태를 확인할 수 없습니다.');
  return data;
}
