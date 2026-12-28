import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from 'react';
import { api } from '../lib/api';

interface MessageContextValue {
  unreadMessages: number;
  refreshUnreadMessages: () => Promise<void>;
  setUnreadMessages: (count: number) => void;
}

const POLL_MS = 15_000;
const MessageContext = createContext<MessageContextValue | null>(null);

export function MessageProvider({ children }: { children: ReactNode }) {
  const [unreadMessages, setUnreadMessages] = useState<number>(0);
  const inFlight = useRef(false);

  const refreshUnreadMessages = useCallback(async () => {
    if (inFlight.current) return;
    inFlight.current = true;
    try {
      const res = await api.get<{ count: number }>('/messages/non-lus');
      if (typeof res?.count === 'number') {
        setUnreadMessages(res.count);
      }
    } catch {
      // Keep last known count on transient failure
    } finally {
      inFlight.current = false;
    }
  }, []);

  useEffect(() => {
    refreshUnreadMessages();
    const timer = window.setInterval(refreshUnreadMessages, POLL_MS);
    return () => window.clearInterval(timer);
  }, [refreshUnreadMessages]);

  return (
    <MessageContext.Provider value={{ unreadMessages, refreshUnreadMessages, setUnreadMessages }}>
      {children}
    </MessageContext.Provider>
  );
}

export function useMessages() {
  const ctx = useContext(MessageContext);
  if (!ctx) throw new Error('useMessages must be used inside MessageProvider');
  return ctx;
}
