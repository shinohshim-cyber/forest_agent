import { useState } from 'react';
import { listNotifications, markRead } from '../api/notificationApi';
import type { Notification } from '../models/plan';
import { usePlanWrite } from './usePlanWrite';
import { useResource } from './useResource';
import { useApp } from './AppContext';

export function useNotificationsController() {
  const { sample } = useApp();
  const [unread, updateUnread] = useState(false);
  const [page, setPage] = useState(0);
  const list = useResource(`notifications:${sample}:${unread}:${page}`, signal => listNotifications(sample, unread, page, signal));
  const write = usePlanWrite();
  async function read(notification: Notification) { if (await write.execute(signal => markRead(notification, signal))) list.refresh(); }
  return { sample, unread, setUnread: (value: boolean) => { updateUnread(value); setPage(0); }, page, setPage, list, write, read };
}
