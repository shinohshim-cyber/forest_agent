import { apiClient } from './apiClient';
import type { Page } from '../models/domain';
import type { Notification } from '../models/plan';

export async function listNotifications(sample: boolean, unreadOnly: boolean, page: number, signal: AbortSignal): Promise<Page<Notification>> {
  const data = (await apiClient.get<Page<Notification>>('/notifications', { params: { isSample: sample, unreadOnly, page, size: 20 }, signal })).data;
  if (data.items.some(n => n.isSample !== sample)) throw new Error('알림의 실제·샘플 모드가 다릅니다.');
  return data;
}
