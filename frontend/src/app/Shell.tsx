import { useEffect, useLayoutEffect, type ReactNode } from 'react';
import { sectionFor } from '../ui/fx';
import { NavLink, useLocation } from 'react-router-dom';
import { ActionIcon, Avatar, Menu, ThemeIcon, Tooltip, UnstyledButton, useComputedColorScheme, useMantineColorScheme } from '@mantine/core';
import {
  IconBell, IconBriefcase, IconCalendarEvent, IconChecklist, IconFileText, IconLayoutDashboard, IconLogout,
  IconMoon, IconSchool, IconSearch, IconSend, IconSettings, IconSun, IconUser, IconUsers,
} from '../ui/icons';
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
  const { pathname } = useLocation();
  const { setColorScheme } = useMantineColorScheme();
  const colorScheme = useComputedColorScheme('dark', { getInitialValueInEffect: false });
  const isDark = colorScheme === 'dark';
  const toggleTheme = () => setColorScheme(isDark ? 'light' : 'dark');
  const { unreadCount, refreshCount } = useNotifications();
  const name = user!.raisonSociale || fullName(user);
  const items: [string, string, typeof IconBell][] = [...NAV[user!.role], ['/notifications', 'Alertes', IconBell]];

  useEffect(() => {
    refreshCount();
  }, [pathname, refreshCount]);

  // Colours of the current section, set on <html> so dialogs and drawers follow too.
  const section = sectionFor(user!.role, pathname);
  useLayoutEffect(() => {
    const root = document.documentElement;
    root.style.setProperty('--a', section.a);
    root.style.setProperty('--b', section.b);
  }, [section.a, section.b]);

  return (
    <>
      <nav className="rail glass" aria-label="Navigation principale">
        <ThemeIcon className="rail-brand" size={46} radius={16} variant="gradient" gradient={{ from: section.a, to: section.b, deg: 135 }}>
          <IconSchool size={24} />
        </ThemeIcon>
        <div className="rail-links">
          {items.map(([path, label, Icon]) => (
            <NavLink key={path} to={path} end={path === '/'} className="rail-link"
              style={{ '--c': sectionFor(user!.role, path).a, '--d': sectionFor(user!.role, path).b } as React.CSSProperties}>
              <Icon size={21} stroke={1.6} />
              <span>{label}</span>
              {path === '/notifications' && unreadCount > 0 && <span className="rail-count">{unreadCount}</span>}
            </NavLink>
          ))}
        </div>
        <Tooltip label={isDark ? 'Mode clair' : 'Mode sombre'} position="right" withArrow>
          <ActionIcon
            variant="subtle"
            color="gray"
            size={38}
            radius="xl"
            aria-label={isDark ? 'Passer en mode clair' : 'Passer en mode sombre'}
            onClick={toggleTheme}
            style={{ flexShrink: 0 }}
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
      <main className="stage" key={pathname}>{children}</main>
    </>
  );
}
