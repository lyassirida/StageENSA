import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react';
import { notifications as toast } from '@mantine/notifications';
import { api } from '../lib/api';

export interface NotificationItem {
  id: number;
  titre: string;
  message: string;
  lue: boolean;
  dateCreation: string;
}

interface NotificationContextValue {
  items: NotificationItem[] | null;
  unreadCount: number;
  loading: boolean;
  error: string | null;
  markingId: number | null;
  markingAll: boolean;
  refreshCount: () => Promise<void>;
  refreshList: () => Promise<void>;
  markRead: (id: number) => Promise<void>;
  markAllRead: () => Promise<void>;
}

const POLL_INTERVAL_MS = 30_000;
const NotificationContext = createContext<NotificationContextValue | null>(null);

export function NotificationProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<NotificationItem[] | null>(null);
  const [unreadCount, setUnreadCount] = useState<number>(0);
  const [loading, setLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [markingId, setMarkingId] = useState<number | null>(null);
  const [markingAll, setMarkingAll] = useState<boolean>(false);

  const countInFlight = useRef(false);
  const listInFlight = useRef(false);
  const hasLoadedList = useRef(false);
  const activeMarkIds = useRef<Set<number>>(new Set());
  const markAllInFlight = useRef(false);

  const refreshCount = useCallback(async () => {
    if (countInFlight.current) return;
    countInFlight.current = true;
    try {
      const res = await api.get<{ count: number }>('/notifications/non-lues');
      if (typeof res?.count === 'number') {
        setUnreadCount(res.count);
      }
    } catch {
      // Keep last known count on transient background error
    } finally {
      countInFlight.current = false;
    }
  }, []);

  const refreshList = useCallback(async () => {
    if (listInFlight.current) return;
    listInFlight.current = true;
    if (!hasLoadedList.current) setLoading(true);
    setError(null);
    try {
      const data = await api.get<NotificationItem[]>('/notifications');
      const list = Array.isArray(data) ? data : [];
      hasLoadedList.current = true;
      setItems(list);
      setUnreadCount(list.filter((n) => !n.lue).length);
    } catch (err) {
      setError((err as Error).message || 'Impossible de charger les notifications.');
    } finally {
      setLoading(false);
      listInFlight.current = false;
    }
  }, []);

  const markRead = useCallback(async (id: number) => {
    if (activeMarkIds.current.has(id)) return;
    const target = items?.find((n) => n.id === id);
    if (target?.lue) return;

    activeMarkIds.current.add(id);
    setMarkingId(id);
    try {
      await api.post(`/notifications/${id}/lire`);
      setItems((prev) =>
        prev ? prev.map((n) => (n.id === id ? { ...n, lue: true } : n)) : prev,
      );
      setUnreadCount((prev) => Math.max(0, prev - 1));
    } catch (err) {
      toast.show({ color: 'red', message: (err as Error).message || 'Impossible de marquer la notification comme lue.' });
    } finally {
      activeMarkIds.current.delete(id);
      setMarkingId((cur) => (cur === id ? null : cur));
    }
  }, [items]);

  const markAllRead = useCallback(async () => {
    if (markAllInFlight.current) return;
    markAllInFlight.current = true;
    setMarkingAll(true);
    try {
      await api.post('/notifications/lire-tout');
      setItems((prev) => (prev ? prev.map((n) => ({ ...n, lue: true })) : prev));
      setUnreadCount(0);
    } catch (err) {
      toast.show({ color: 'red', message: (err as Error).message || 'Impossible de tout marquer comme lu.' });
    } finally {
      markAllInFlight.current = false;
      setMarkingAll(false);
    }
  }, []);

  useEffect(() => {
    refreshCount();
    const timer = window.setInterval(() => {
      refreshCount();
      if (hasLoadedList.current) {
        refreshList();
      }
    }, POLL_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [refreshCount, refreshList]);

  return (
    <NotificationContext.Provider
      value={{
        items,
        unreadCount,
        loading,
        error,
        markingId,
        markingAll,
        refreshCount,
        refreshList,
        markRead,
        markAllRead,
      }}
    >
      {children}
    </NotificationContext.Provider>
  );
}

export function useNotifications() {
  const ctx = useContext(NotificationContext);
  if (!ctx) throw new Error('useNotifications must be used inside NotificationProvider');
  return ctx;
}
