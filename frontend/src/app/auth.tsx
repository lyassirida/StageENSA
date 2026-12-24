import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { api } from '../lib/api';

export type Role = 'ETUDIANT' | 'ENTREPRISE' | 'ENSEIGNANT' | 'COORDINATEUR';
export interface User {
  id: number; email: string; nom: string; prenom: string; role: Role;
  validee?: boolean; raisonSociale?: string; filiereCode?: string; anneeEtude?: number;
}
interface Auth {
  user: User | null; ready: boolean;
  login: (email: string, password: string, role?: Role) => Promise<void>;
  logout: () => Promise<void>;
}

const Ctx = createContext<Auth>(null!);
export const useAuth = () => useContext(Ctx);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    api.get<User>('/auth/session').then(setUser).catch(() => setUser(null)).finally(() => setReady(true));
  }, []);

  const login = useCallback(async (email: string, password: string, role?: Role) => {
    await api.post('/auth/login', { email, password, role });
    setUser(await api.get<User>('/auth/session'));
  }, []);
  const logout = useCallback(async () => {
    await api.post('/auth/logout').catch(() => undefined);
    setUser(null);
  }, []);

  return <Ctx.Provider value={{ user, ready, login, logout }}>{children}</Ctx.Provider>;
}
