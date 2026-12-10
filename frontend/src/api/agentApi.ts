import { apiClient } from './apiClient';
import { checkSlot } from './analysisApi';
import type { ChatResponse, ChatSession, ChatMessage, Page } from '../models/domain';
import { idPath } from '../utils/format';

export async function sendMessage(message: string, sample: boolean, sessionId: string | undefined, recommend: boolean, signal: AbortSignal): Promise<ChatResponse> {
  const data = (await apiClient.post<ChatResponse>(recommend ? '/ai/recommend' : '/ai/chat', { message, isSample: sample, sessionId }, { signal, timeout: 120_000 })).data;
  idPath(data.sessionId);
  if (!data.conditions || typeof data.answer !== 'string' || !Array.isArray(data.missingFields) || !Array.isArray(data.recommendations) || !Array.isArray(data.evidence) || !['ANSWERED', 'CLARIFICATION', 'NO_MATCH', 'PARTIAL'].includes(data.status)) throw new Error('대화 응답 형식을 확인할 수 없습니다.');
  data.evidence.forEach(e => { if (e.forest.isSample !== sample) throw new Error('대화 근거의 데이터 모드가 다릅니다.'); });
  data.recommendations.forEach(r => checkSlot(r.analysis, r.forestId, sample));
  return data;
}
export async function sessions(page: number, signal: AbortSignal): Promise<Page<ChatSession>> {
  return (await apiClient.get<Page<ChatSession>>('/ai/sessions', { params: { page, size: 20 }, signal })).data;
}
export async function messages(sessionId: string, page: number, signal: AbortSignal): Promise<Page<ChatMessage>> {
  return (await apiClient.get<Page<ChatMessage>>(`/ai/sessions/${idPath(sessionId)}/messages`, { params: { page, size: 20 }, signal })).data;
}
