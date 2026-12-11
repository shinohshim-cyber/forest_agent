import { useState } from 'react';
import { listNotifications } from '../api/notificationApi';
import { useResource } from './useResource';
import { useApp } from './AppContext';

export function useNotificationsController() {
  const { sample } = useApp();
  const [unread, updateUnread] = useState(false);
  const [page, setPage] = useState(0);
  const list = useResource(`notifications:${sample}:${unread}:${page}`, signal => listNotifications(sample, unread, page, signal));
  return { sample, unread, setUnread: (value: boolean) => { updateUnread(value); setPage(0); }, page, setPage, list };
}
