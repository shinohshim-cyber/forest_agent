import { apiClient } from './apiClient';
import type { Forest, ForestDetail, Page } from '../models/domain';
import { idPath } from '../utils/format';

function mode(forest: Forest, sample: boolean) {
  idPath(forest.id);
  if (forest.isSample !== sample) throw new Error('응답 자료의 실제/샘플 구분이 요청과 다릅니다.');
}
export async function listForests(sample: boolean, q: string, page: number, signal: AbortSignal): Promise<Page<Forest>> {
  const data = (await apiClient.get<Page<Forest>>('/forests', { params: { isSample: sample, q, page, size: 20 }, signal })).data;
  if (!Array.isArray(data.items)) throw new Error('장소 목록의 응답 형식을 확인할 수 없습니다.');
  data.items.forEach(f => mode(f, sample));
  return data;
}
export async function forestDetail(id: string, sample: boolean, signal: AbortSignal): Promise<ForestDetail> {
  const data = (await apiClient.get<ForestDetail>(`/forests/${idPath(id)}`, { params: { isSample: sample }, signal })).data;
  mode(data, sample);
  if (data.id !== id) throw new Error('장소 응답이 요청과 다릅니다.');
  return data;
}
