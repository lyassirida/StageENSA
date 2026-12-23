import React, { useEffect, useMemo, useState } from 'react';
import { useTableLabels } from './useTableLabels';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Bell,
  Briefcase,
  Building2,
  Calendar,
  CheckSquare,
  FileText,
  GraduationCap,
  LayoutDashboard,
  LogOut,
  Settings,
  User,
  Users,
  Moon,
  Sun,
  Menu,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import api from '../api/client';

interface NavItem {
  to: string;
  label: string;
  icon: React.ReactNode;
  end?: boolean;
}

const ROLE_LABELS: Record<string, string> = {
  ETUDIANT: 'Étudiant',
  ENTREPRISE: 'Entreprise',
  ENSEIGNANT: 'Enseignant',
  COORDINATEUR: 'Coordinateur',
};

const NAV_BY_ROLE: Record<string, { section: string; items: NavItem[] }> = {
  ETUDIANT: {
    section: 'Espace stage',
    items: [
      { to: '/etudiant', label: 'Aperçu', icon: <LayoutDashboard size={16} />, end: true },
      { to: '/etudiant/offres', label: 'Offres', icon: <Briefcase size={16} /> },
      { to: '/etudiant/candidatures', label: 'Candidatures', icon: <CheckSquare size={16} /> },
      { to: '/etudiant/convention', label: 'Convention', icon: <FileText size={16} /> },
      { to: '/etudiant/profil', label: 'Profil', icon: <User size={16} /> },
    ],
  },
  ENTREPRISE: {
    section: 'Recrutement',
    items: [
      { to: '/entreprise', label: 'Mes offres', icon: <Briefcase size={16} />, end: true },
      { to: '/entreprise/candidatures', label: 'Candidatures', icon: <Users size={16} /> },
      { to: '/entreprise/conventions', label: 'Conventions', icon: <FileText size={16} /> },
      { to: '/entreprise/profil', label: 'Profil', icon: <User size={16} /> },
    ],
  },
  ENSEIGNANT: {
    section: 'Suivi académique',
    items: [
      { to: '/enseignant', label: 'Encadrements & Jury', icon: <GraduationCap size={16} />, end: true },
      { to: '/enseignant/profil', label: 'Profil', icon: <User size={16} /> },
    ],
  },
  COORDINATEUR: {
    section: 'Gouvernance filière',
    items: [
      { to: '/coordinateur', label: 'Pilotage', icon: <LayoutDashboard size={16} />, end: true },
      { to: '/coordinateur/gestion', label: 'Validations', icon: <Building2 size={16} /> },
      { to: '/coordinateur/soutenances', label: 'Soutenances', icon: <Calendar size={16} /> },
      { to: '/coordinateur/admin', label: 'Paramètres', icon: <Settings size={16} /> },
      { to: '/coordinateur/profil', label: 'Profil', icon: <User size={16} /> },
    ],
  },
};

function resolveAcademicYearLabel(annees: any[]): string {
  if (!Array.isArray(annees) || annees.length === 0) return '';
  const active = annees.find((a) => a.active);
  if (active?.libelle) {
    return active.cloturee ? `${active.libelle} · archivée` : active.libelle;
  }
  const latest = [...annees].sort((a, b) => {
    const ya = parseInt((String(a.libelle || '').match(/(\d{4})/) || ['0'])[0], 10);
    const yb = parseInt((String(b.libelle || '').match(/(\d{4})/) || ['0'])[0], 10);
    return yb - ya || String(b.libelle || '').localeCompare(String(a.libelle || ''));
  })[0];
  if (!latest?.libelle) return '';
  return latest.cloturee ? `${latest.libelle} · archivée` : latest.libelle;
}

export const Layout: React.FC = () => {
  const contentRef = React.useRef<HTMLElement>(null);
  useTableLabels(contentRef);
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [unread, setUnread] = useState(0);
  const [yearLabel, setYearLabel] = useState('');
  // The workspace has its own light/dark choice (light by default), so the
  // sign-in pages keep their own theme.
  const [mode, setMode] = useState<'light' | 'dark'>(
    () => (localStorage.getItem('stageensa-app-mode') === 'dark' ? 'dark' : 'light')
  );
  useEffect(() => localStorage.setItem('stageensa-app-mode', mode), [mode]);

  useEffect(() => {
    api.get<{ count: number }>('/notifications/non-lues')
      .then((res) => setUnread(res.data.count))
      .catch(() => {});
  }, [location.pathname]);

  useEffect(() => {
    api.get('/public/referentiels')
      .then((res) => setYearLabel(resolveAcademicYearLabel(res.data.annees || [])))
      .catch(() => {});
  }, [location.pathname]);

  const navConfig = user ? NAV_BY_ROLE[user.role] : undefined;

  const initials = useMemo(() => {
    const p = user?.prenom?.[0] || '';
    const n = user?.nom?.[0] || '';
    return (p + n || user?.role?.[0] || 'U').toUpperCase();
  }, [user]);

  const displayName = user?.role === 'ENTREPRISE' && user?.raisonSociale
    ? user.raisonSociale
    : `${user?.prenom || ''} ${user?.nom || ''}`.trim() || user?.email;

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const items = navConfig?.items ?? [];
  const current = location.pathname === '/notifications'
    ? 'Notifications'
    : items.find((i) => (i.end ? location.pathname === i.to : location.pathname.startsWith(i.to)))?.label;
  const [menuOpen, setMenuOpen] = useState(false);
  useEffect(() => setMenuOpen(false), [location.pathname]);

  const linkClass = ({ isActive }: { isActive: boolean }) => (isActive ? 'active' : '');

  return (
    <div className="app" data-mode={mode} data-role={user?.role}>
      {menuOpen && <div className="app-overlay" aria-hidden="true" onClick={() => setMenuOpen(false)} />}

      <aside className={`app-side ${menuOpen ? 'open' : ''}`}>
        <Link to="/" className="app-brand">
          <img src="/ensa-logo.png" alt="ENSA Khouribga" />
          <span>
            <strong>StageENSA</strong>
            <small>ENSA Khouribga</small>
          </span>
        </Link>

        <nav className="app-nav" aria-label="Navigation principale">
          <p>{navConfig?.section}</p>
          {items.map((item) => (
            <NavLink key={item.to} to={item.to} end={item.end} className={linkClass}>
              {item.icon}
              <span>{item.label}</span>
            </NavLink>
          ))}
          <p>Compte</p>
          <NavLink to="/notifications" className={linkClass}>
            <Bell size={16} />
            <span>Notifications</span>
            {unread > 0 && <em>{unread > 99 ? '99+' : unread}</em>}
          </NavLink>
        </nav>

        <div className="app-user">
          <span className="app-avatar" aria-hidden="true">{initials}</span>
          <span className="app-user-meta" title={user?.email}>
            <strong>{displayName}</strong>
            <small>
              {user?.role ? ROLE_LABELS[user.role] || user.role : ''}
              {user?.filiereCode ? ` · ${user.filiereCode}` : ''}
            </small>
          </span>
          <button type="button" onClick={handleLogout} title="Se déconnecter" aria-label="Se déconnecter">
            <LogOut size={16} />
          </button>
        </div>
      </aside>

      <div className="app-body">
        <header className="app-top">
          <button type="button" className="app-tool app-burger" onClick={() => setMenuOpen((o) => !o)} aria-label="Menu" aria-expanded={menuOpen}>
            {menuOpen ? <X size={17} /> : <Menu size={17} />}
          </button>
          <div className="app-crumb">
            <span>{navConfig?.section}</span>
            {current && <><span aria-hidden="true">/</span><strong>{current}</strong></>}
          </div>
          {yearLabel && <span className="app-year">Année {yearLabel}</span>}
          <button
            type="button"
            className="app-tool"
            onClick={() => setMode(mode === 'light' ? 'dark' : 'light')}
            aria-label={mode === 'light' ? 'Activer le mode sombre' : 'Activer le mode clair'}
          >
            {mode === 'light' ? <Moon size={16} /> : <Sun size={16} />}
          </button>
          <NavLink to="/notifications" className="app-tool" aria-label="Notifications">
            <Bell size={16} />
            {unread > 0 && <i />}
          </NavLink>
        </header>

        <main className="app-main" ref={contentRef}>
          <div key={location.pathname} className="page-transition">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
};
