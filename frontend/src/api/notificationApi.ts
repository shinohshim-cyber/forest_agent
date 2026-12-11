import { apiClient } from './apiClient';
import type { Page } from '../models/domain';
import type { Notification } from '../models/plan';
import { idPath } from '../utils/format';

export async function listNotifications(sample: boolean, unreadOnly: boolean, page: number, signal: AbortSignal): Promise<Page<Notification>> {
  const data = (await apiClient.get<Page<Notification>>('/notifications', { params: { isSample: sample, unreadOnly, page, size: 20 }, signal })).data;
  if (data.items.some(n => n.isSample !== sample)) throw new Error('알림의 실제·샘플 모드가 다릅니다.');
  return data;
}
export async function markRead(notification: Notification, signal: AbortSignal): Promise<Notification> {
  const data = (await apiClient.patch<Notification>(`/notifications/${idPath(notification.id)}/read`, null, { params: { isSample: notification.isSample }, signal })).data;
  if (data.id !== notification.id || data.isSample !== notification.isSample || !data.readAt) throw new Error('알림 읽음 결과를 확인할 수 없습니다.');
  return data;
}
