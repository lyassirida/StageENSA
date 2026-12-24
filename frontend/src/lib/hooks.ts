import { useCallback, useEffect, useRef, useState } from 'react';
import { notifications } from '@mantine/notifications';
import { api } from './api';

export function useApi<T = any>(path: string | null) {
  const [data, setData] = useState<T>();
  const [error, setError] = useState<string>();
  const [loading, setLoading] = useState(!!path);
  const latest = useRef(0);
  const current = useRef(path);

  const reload = useCallback(async () => {
    const ticket = ++latest.current;
    if (!path) { setLoading(false); return; }
    if (current.current !== path) { current.current = path; setData(undefined); }
    setLoading(true);
    try {
      const value = await api.get<T>(path);
      if (ticket === latest.current) { setData(value ?? undefined); setError(undefined); }
    } catch (e) {
      if (ticket === latest.current) setError((e as Error).message);
    } finally {
      if (ticket === latest.current) setLoading(false);
    }
  }, [path]);

  useEffect(() => { reload(); }, [reload]);
  return { data, error, loading, reload };
}

export const notifyError = (e: unknown) =>
  notifications.show({ color: 'red', title: 'Action impossible', message: (e as Error).message });

/** Runs a mutation once at a time, with success and error feedback. */
export function useAction() {
  const [busy, setBusy] = useState(false);
  const run = useCallback(async (fn: () => Promise<unknown>, success?: string) => {
    setBusy(true);
    try {
      await fn();
      if (success) notifications.show({ color: 'teal', message: success });
      return true;
    } catch (e) {
      notifyError(e);
      return false;
    } finally {
      setBusy(false);
    }
  }, []);
  return { busy, run };
}
