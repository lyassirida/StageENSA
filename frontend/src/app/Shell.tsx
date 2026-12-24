import { useEffect, type ReactNode } from 'react';
import { Search } from '../ui/search';
import { NavLink, useLocation } from 'react-router-dom';
import { ActionIcon, Avatar, Menu, ThemeIcon, Tooltip, UnstyledButton, useComputedColorScheme, useMantineColorScheme } from '@mantine/core';
import {
  IconChevronRight, IconBell, IconBriefcase, IconCalendarEvent, IconChecklist, IconFileText, IconLayoutDashboard, IconLogout,
  IconMoon, IconSchool, IconSearch, IconSend, IconSettings, IconSun, IconUser, IconUsers,
} from '../ui/icons';
import { useApi } from '../lib/hooks';
import { fullName, initials, ROLES } from '../lib/format';
import { useAuth, type Role } from './auth';
import { useNotifications } from './notifications';

const NAV: Record<Role, [path: string, label: string, icon: typeof IconBell][]> = {
  ETUDIANT: [
    ['/', 'Accueil', IconLayoutDashboard], ['/offres', 'Offres', IconSearch],
    ['/candidatures', 'Candidatures', IconSend], ['/stage', 'Mon stage', IconFileText],
  ],
  ENTREPRISE: [['/', 'Offres', IconBriefcase], ['/candidatures', 'Candidats', IconUsers], ['/conventions', 'Conventions', IconFileText]],
  ENSEIGNANT: [['/', 'Stagiaires', IconUsers], ['/jurys', 'Jurys', IconCalendarEvent]],
  COORDINATEUR: [
    ['/', 'Aperçu', IconLayoutDashboard], ['/validations', 'Validations', IconChecklist],
    ['/soutenances', 'Soutenances', IconCalendarEvent], ['/administration', 'Gestion', IconSettings],
  ],
};

export default function Shell({ children }: { children: ReactNode }) {
  const { user, logout } = useAuth();
  const { pathname, search } = useLocation();
  const { setColorScheme } = useMantineColorScheme();
  const colorScheme = useComputedColorScheme('dark', { getInitialValueInEffect: false });
  const isDark = colorScheme === 'dark';
  const toggleTheme = () => setColorScheme(isDark ? 'light' : 'dark');
  const { unreadCount, refreshCount } = useNotifications();
  const name = user!.raisonSociale || fullName(user);
  const refs = useApi('/public/referentiels');
  const year = refs.data?.annees?.find((a: any) => a.active)?.libelle;
  const items: [string, string, typeof IconBell][] = [...NAV[user!.role], ['/agenda', 'Agenda', IconCalendarEvent], ['/notifications', 'Alertes', IconBell]];

  useEffect(() => {
    refreshCount();
  }, [pathname, refreshCount]);

  return (
    <>
      <nav className="rail glass" aria-label="Navigation principale">
        <ThemeIcon className="rail-brand" size={46} radius={16} variant="gradient" gradient={{ from: '#7a66f0', to: '#5a7cf0', deg: 135 }}>
          <IconSchool size={24} />
        </ThemeIcon>
        <div className="rail-links">
          {items.map(([path, label, Icon]) => (
            <NavLink key={path} to={path} end={path === '/'} className={({ isActive }) => `rail-link${isActive ? ' active' : ''}${path === '/agenda' ? ' wide-only' : ''}`}>
              <Icon size={21} stroke={1.6} />
              <span>{label}</span>
              {path === '/notifications' && unreadCount > 0 && <span className="rail-count">{unreadCount}</span>}
            </NavLink>
          ))}
        </div>
        <Tooltip className="wide-only" label={isDark ? 'Mode clair' : 'Mode sombre'} position="right" withArrow>
          <ActionIcon
            variant="subtle"
            color="gray"
            size={38}
            radius="xl"
            aria-label={isDark ? 'Passer en mode clair' : 'Passer en mode sombre'}
            onClick={toggleTheme}
            style={{ flexShrink: 0 }}
            className="wide-only"
          >
            {isDark ? <IconSun size={19} /> : <IconMoon size={19} />}
          </ActionIcon>
        </Tooltip>
        <Menu position="right-end" width={240} shadow="xl">
          <Menu.Target>
            <UnstyledButton aria-label="Menu du compte" style={{ flexShrink: 0 }}>
              <Avatar radius="xl" size={44} variant="gradient" gradient={{ from: '#e0609f', to: '#8272f4', deg: 135 }}>{initials(name)}</Avatar>
            </UnstyledButton>
          </Menu.Target>
          <Menu.Dropdown>
            <Menu.Label>{name} · {ROLES[user!.role]}<br />{user!.email}</Menu.Label>
            <Menu.Item component={NavLink} to="/compte" leftSection={<IconUser size={16} />}>Mon profil</Menu.Item>
            <Menu.Item onClick={toggleTheme} leftSection={isDark ? <IconSun size={16} /> : <IconMoon size={16} />}>
              {isDark ? 'Mode clair' : 'Mode sombre'}
            </Menu.Item>
            <Menu.Item color="red" onClick={logout} leftSection={<IconLogout size={16} />}>Se déconnecter</Menu.Item>
          </Menu.Dropdown>
        </Menu>
      </nav>
      <main className="stage" key={pathname + search}>
        <div className="topbar">
          <div className="crumbs">
            <span>ENSA Khouribga</span><IconChevronRight size={13} />
            <b>{items.find(([p]) => p === pathname)?.[1] ?? (pathname === '/compte' ? 'Mon profil' : 'StageENSA')}</b>
          </div>
          <div className="crumbs">
            <Search role={user!.role} pages={items.map(([path, label]) => [path, label] as [string, string])} />
            <NavLink to="/agenda" className="chip phone-only" aria-label="Agenda"><IconCalendarEvent size={15} /></NavLink>
            {year && <span className="chip year"><i />Année {year}</span>}
            <span className="today">{new Date().toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' })}</span>
          </div>
        </div>
        {children}
        <footer className="foot">StageENSA · Gestion des stages et PFE · École Nationale des Sciences Appliquées de Khouribga</footer>
      </main>
    </>
  );
}
