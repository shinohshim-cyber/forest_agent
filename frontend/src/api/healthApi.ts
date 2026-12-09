import { apiClient } from './apiClient';
import type { AiHealth, SpringHealth } from '../models/health';

export async function getSpringHealth(signal: AbortSignal): Promise<SpringHealth> {
  return (await apiClient.get<SpringHealth>('/health', { signal })).data;
}

export async function getAiHealth(signal: AbortSignal): Promise<AiHealth> {
  return (await apiClient.get<AiHealth>('/health/ai', { signal })).data;
}
