import { apiClient } from './apiClient';
import type { AnalysisSlot, Profile, Unavailable } from '../models/domain';
import { idPath } from '../utils/format';

export function checkSlot(slot: AnalysisSlot, id: string, sample: boolean) {
  if (slot.forestId !== id || slot.phytoncide.isSample !== sample || slot.visitScore.isSample !== sample) throw new Error('분석 근거의 장소 또는 데이터 모드가 다릅니다.');
  for (const source of [slot.weather, slot.airObservation]) {
    if (source.isSample !== sample || ('forestId' in source && source.forestId !== id)) throw new Error('환경 근거의 장소 또는 데이터 모드가 다릅니다.');
  }
}
export async function forecast(id: string, sample: boolean, from: string, to: string, profile: Profile, signal: AbortSignal): Promise<AnalysisSlot[] | Unavailable> {
  const data = (await apiClient.get<AnalysisSlot[] | Unavailable>(`/forests/${idPath(id)}/forecast`, { params: { from, to, profile, isSample: sample }, signal })).data;
  if (Array.isArray(data)) {
    data.forEach(slot => {
      checkSlot(slot, id, sample);
      if (!(Date.parse(slot.validAt) >= Date.parse(from) && Date.parse(slot.validAt) < Date.parse(to))) throw new Error('예보 대상 시각이 요청 범위를 벗어났습니다.');
    });
  } else if (data.status !== 'UNAVAILABLE' || data.isSample !== sample) throw new Error('분석 응답 형식을 확인할 수 없습니다.');
  return data;
}
export async function analysis(id: string, sample: boolean, validAt: string, signal: AbortSignal): Promise<AnalysisSlot | Unavailable> {
  const data = (await apiClient.get<AnalysisSlot | Unavailable>(`/forests/${idPath(id)}/analysis`, { params: { validAt, profile: 'BALANCED', isSample: sample }, signal })).data;
  if ('forestId' in data) {
    checkSlot(data, id, sample);
    if (Date.parse(data.validAt) !== Date.parse(validAt)) throw new Error('분석 대상 시각이 요청과 다릅니다.');
  } else if (data.status !== 'UNAVAILABLE' || data.isSample !== sample) throw new Error('분석 응답 형식을 확인할 수 없습니다.');
  return data;
}
