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
  Menu,
  PanelLeftClose,
  PanelLeftOpen,
  Settings,
  User,
  Users,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { ThemeToggle } from './ui/ThemeToggle';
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
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);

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

  useEffect(() => {
    setMobileOpen(false);
  }, [location.pathname]);

  const navConfig = user ? NAV_BY_ROLE[user.role] : undefined;

  const currentPageLabel = useMemo(() => {
    if (location.pathname === '/notifications') return 'Notifications';
    if (!navConfig) return 'Tableau de bord';
    const match = navConfig.items.find((item) =>
      item.end ? location.pathname === item.to : location.pathname.startsWith(item.to)
    );
    return match?.label || navConfig.section;
  }, [location.pathname, navConfig]);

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

  return (
    <div
      className={`workspace-shell ${collapsed ? 'is-collapsed' : ''}`}
      data-role={user?.role}
    >
      {mobileOpen && (
        <div
          className="ws-drawer-backdrop"
          aria-hidden="true"
          onClick={() => setMobileOpen(false)}
        />
      )}

      <aside
        className={`ws-sidebar ${mobileOpen ? 'is-mobile-open' : ''}`}
        aria-label="Navigation principale"
      >
        <Link to="/" className="ws-sidebar-brand">
          <img src="/ensa-logo.png" alt="ENSA Khouribga" className="ws-brand-mark" />
          {(!collapsed || mobileOpen) && (
            <div className="ws-brand-text">
              <span className="ws-brand-name">StageENSA</span>
              <span className="ws-brand-sub">ENSA Khouribga · USMS</span>
            </div>
          )}
        </Link>

        <nav className="ws-nav-scroll">
          {navConfig && (
            <div>
              {(!collapsed || mobileOpen) && (
                <div className="ws-nav-group-label">{navConfig.section}</div>
              )}
              <div className="ws-nav-list">
                {navConfig.items.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    end={item.end}
                    className={({ isActive }) => `ws-nav-link ${isActive ? 'active' : ''}`}
                    title={collapsed && !mobileOpen ? item.label : undefined}
                  >
                    {item.icon}
                    {(!collapsed || mobileOpen) && <span>{item.label}</span>}
                  </NavLink>
                ))}
              </div>
            </div>
          )}

          <div>
            {(!collapsed || mobileOpen) && (
              <div className="ws-nav-group-label">Compte</div>
            )}
            <div className="ws-nav-list">
              <NavLink
                to="/notifications"
                className={({ isActive }) => `ws-nav-link ${isActive ? 'active' : ''}`}
                title={collapsed && !mobileOpen ? 'Notifications' : undefined}
              >
                <Bell size={16} />
                {(!collapsed || mobileOpen) && (
                  <>
                    <span>Notifications</span>
                    {unread > 0 && <span className="ws-nav-badge">{unread}</span>}
                  </>
                )}
              </NavLink>
            </div>
          </div>
        </nav>

        <div className="ws-sidebar-footer">
          <div className="ws-user-card" title={collapsed && !mobileOpen ? displayName : undefined}>
            <div className="ws-avatar">{initials}</div>
            {(!collapsed || mobileOpen) && (
              <div className="ws-user-meta">
                <div className="ws-user-name">{displayName}</div>
                <div className="ws-user-email">{user?.email}</div>
              </div>
            )}
          </div>

          <div className="ws-footer-actions">
            <button
              type="button"
              className="ws-footer-btn danger"
              onClick={handleLogout}
              title="Se déconnecter"
              aria-label="Se déconnecter"
            >
              <LogOut size={14} />
              {(!collapsed || mobileOpen) && <span>Quitter</span>}
            </button>
            <button
              type="button"
              className="ws-footer-btn ws-collapse-btn"
              onClick={() => setCollapsed((c) => !c)}
              title={collapsed ? 'Déplier la barre latérale' : 'Réduire la barre latérale'}
              aria-label={collapsed ? 'Déplier la barre latérale' : 'Réduire la barre latérale'}
            >
              {collapsed ? <PanelLeftOpen size={14} /> : <PanelLeftClose size={14} />}
            </button>
          </div>
        </div>
      </aside>

      <div className="ws-main-column">
        <header className="ws-topbar">
          <div className="ws-topbar-left">
            <button
              type="button"
              className="ws-mobile-btn"
              onClick={() => setMobileOpen((o) => !o)}
              aria-label="Ouvrir le menu"
            >
              {mobileOpen ? <X size={16} /> : <Menu size={16} />}
            </button>
            <div className="ws-breadcrumb">
              <span>{navConfig?.section || 'StageENSA'}</span>
              <span aria-hidden="true">/</span>
              <strong>{currentPageLabel}</strong>
            </div>
          </div>

          <div className="ws-topbar-right">
            {yearLabel && <span className="ws-year-chip">{yearLabel}</span>}
            {user?.role && (
              <span className="ws-role-chip">
                <span className="ws-role-dot" aria-hidden="true" />
                {ROLE_LABELS[user.role] || user.role}
                {user.filiereCode ? ` · ${user.filiereCode}` : ''}
              </span>
            )}
            <ThemeToggle />
            <NavLink to="/notifications" className="ws-icon-link" title="Notifications" aria-label="Notifications">
              <Bell size={15} />
              {unread > 0 && <span className="ws-notif-dot">{unread > 99 ? '99+' : unread}</span>}
            </NavLink>
          </div>
        </header>

        <main className="ws-content" ref={contentRef}>
          <div key={location.pathname} className="page-transition">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
};
