import { useCallback, useEffect, useState, type ReactNode } from 'react';
import { Search } from '../ui/search';
import { Guide } from '../ui/guide';
import { NavLink, useLocation } from 'react-router-dom';
import { ActionIcon, Avatar, Button, Divider, Drawer, Menu, Stack, UnstyledButton, useComputedColorScheme, useMantineColorScheme } from '@mantine/core';
import {
  IconBell, IconBook, IconBriefcase, IconCalendarEvent, IconChecklist, IconChevronRight, IconDots, IconFileText, IconLayoutDashboard, IconLogout,
  IconMoon, IconSchool, IconSearch, IconSend, IconSettings, IconSun, IconUser, IconUsers,
} from '../ui/icons';
import { useApi } from '../lib/hooks';
import { isDemo } from '../lib/api';
import { fullName, initials, ROLES } from '../lib/format';
import { useAuth, type Role } from './auth';
import { useNotifications } from './notifications';

type Item = [path: string, label: string, icon: typeof IconBell];

/** Main pages of each role, grouped the way people think about them. */
const NAV: Record<Role, [group: string, Item[]][]> = {
  ETUDIANT: [['Espace étudiant', [
    ['/', 'Accueil', IconLayoutDashboard], ['/offres', 'Offres', IconSearch],
    ['/candidatures', 'Candidatures', IconSend], ['/stage', 'Mon stage', IconFileText],
  ]]],
  ENTREPRISE: [['Espace entreprise', [['/', 'Offres', IconBriefcase], ['/candidatures', 'Candidats', IconUsers], ['/conventions', 'Conventions', IconFileText]]]],
  ENSEIGNANT: [['Espace enseignant', [['/', 'Stagiaires', IconUsers], ['/jurys', 'Jurys', IconCalendarEvent]]]],
  COORDINATEUR: [
    ['Pilotage', [['/', 'Aperçu', IconLayoutDashboard], ['/validations', 'Validations', IconChecklist], ['/soutenances', 'Soutenances', IconCalendarEvent]]],
    ['Configuration', [['/administration', 'Gestion', IconSettings]]],
  ],
};
const SHARED: [group: string, Item[]][] = [['Agenda et alertes', [['/agenda', 'Agenda', IconCalendarEvent], ['/notifications', 'Alertes', IconBell]]]];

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
  const [searchOpen, setSearchOpen] = useState(false);
  const [guideOpen, setGuideOpen] = useState(false);
  const [moreOpen, setMoreOpen] = useState(false);
  const openSearch = useCallback(() => setSearchOpen(true), []);
  const closeSearch = useCallback(() => setSearchOpen(false), []);
  const groups = [...NAV[user!.role], ...SHARED];
  const items = groups.flatMap(([, list]) => list);
  const pageName = items.find(([p]) => p === pathname)?.[1] ?? (pathname === '/compte' ? 'Mon profil' : 'StageENSA');
  const demo = isDemo();

  useEffect(() => { refreshCount(); }, [pathname, refreshCount]);
  useEffect(() => { window.scrollTo({ top: 0 }); }, [pathname]);

  const link = ([path, label, Icon]: Item, key = path) => (
    <NavLink key={key} to={path} end={path === '/'} onClick={() => setMoreOpen(false)}
      className={({ isActive }) => `side-link${isActive ? ' active' : ''}`}>
      <Icon size={19} stroke={1.7} />
      <span>{label}</span>
      {path === '/notifications' && unreadCount > 0 && <span className="count">{unreadCount}</span>}
    </NavLink>
  );

  const accountMenu = (trigger: ReactNode) => (
    <Menu position="bottom-start" width={260} shadow="xl">
      <Menu.Target>{trigger}</Menu.Target>
      <Menu.Dropdown>
        <Menu.Label>{name} · {ROLES[user!.role]}<br />{user!.email}</Menu.Label>
        <Menu.Item component={NavLink} to="/compte" leftSection={<IconUser size={16} />}>Mon profil</Menu.Item>
        <Menu.Item onClick={toggleTheme} leftSection={isDark ? <IconSun size={16} /> : <IconMoon size={16} />}>
          {isDark ? 'Passer en mode clair' : 'Passer en mode sombre'}
        </Menu.Item>
        <Menu.Divider />
        <Menu.Item color="red" onClick={logout} leftSection={<IconLogout size={16} />}>Se déconnecter</Menu.Item>
      </Menu.Dropdown>
    </Menu>
  );

  return (
    <>
      <aside className="side" aria-label="Menu principal">
        <NavLink to="/" className="side-brand">
          <img src="/ensa-logo.png" alt="" />
          <div><b>StageENSA</b><small>ENSA Khouribga</small></div>
        </NavLink>
        <button type="button" className="side-search" onClick={openSearch}>
          <IconSearch size={16} /><span>Rechercher…</span><kbd>Ctrl K</kbd>
        </button>
        <nav className="side-nav">
          {groups.map(([group, list]) => (
            <div key={group}>
              <div className="side-label">{group}</div>
              {list.map((item) => link(item))}
            </div>
          ))}
        </nav>
        <div className="side-foot">
          <button type="button" className="side-link quiet" onClick={() => setGuideOpen(true)}>
            <IconBook size={19} stroke={1.7} /><span>Où trouver ?</span>
          </button>
          {accountMenu(
            <UnstyledButton className="side-account" aria-label="Menu du compte">
              <Avatar radius={12} size={36} variant="light" color="marine">{initials(name)}</Avatar>
              <div className="who"><b>{name}</b><small>{ROLES[user!.role]}</small></div>
              <IconChevronRight size={16} />
            </UnstyledButton>,
          )}
        </div>
      </aside>

      <header className="m-head">
        <NavLink to="/" className="side-brand">
          <img src="/ensa-logo.png" alt="" /><div><b>StageENSA</b></div>
        </NavLink>
        <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
          <button type="button" className="m-icon" onClick={openSearch} aria-label="Rechercher"><IconSearch size={18} /></button>
          {accountMenu(
            <UnstyledButton className="m-icon" aria-label="Menu du compte" style={{ padding: 0 }}>
              <Avatar radius={12} size={36} variant="light" color="marine">{initials(name)}</Avatar>
            </UnstyledButton>,
          )}
        </div>
      </header>

      <main className="stage" key={pathname + search}>
        <div className="topbar">
          <div className="crumbs">
            <span>{ROLES[user!.role]}</span><IconChevronRight size={13} /><b>{pageName}</b>
          </div>
          <div className="crumbs">
            {demo && <span className="chip"><i />Aperçu · données d’exemple</span>}
            {year && <span className="chip"><i />Année {year}</span>}
            <span className="today">{new Date().toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' })}</span>
          </div>
        </div>
        {children}
        <footer className="foot">StageENSA · Gestion des stages et PFE · École Nationale des Sciences Appliquées de Khouribga</footer>
      </main>

      <nav className="m-bar" aria-label="Navigation principale">
        {NAV[user!.role][0][1].map((item) => link(item, 'm' + item[0]))}
        <button type="button" className="side-link" onClick={() => setMoreOpen(true)} aria-label="Plus de pages">
          <IconDots size={20} /><span>Plus</span>
        </button>
      </nav>

      <Drawer opened={moreOpen} onClose={() => setMoreOpen(false)} position="bottom" size="auto" title="Tout le menu" withCloseButton>
        <Stack gap={4}>
          {items.map((item) => link(item, 'd' + item[0]))}
          <Divider my={8} />
          <button type="button" className="side-link" onClick={() => { setMoreOpen(false); setGuideOpen(true); }}><IconBook size={19} stroke={1.7} /><span>Où trouver ?</span></button>
          <button type="button" className="side-link" onClick={toggleTheme}>{isDark ? <IconSun size={19} /> : <IconMoon size={19} />}<span>{isDark ? 'Mode clair' : 'Mode sombre'}</span></button>
          <NavLink to="/compte" onClick={() => setMoreOpen(false)} className={({ isActive }) => `side-link${isActive ? ' active' : ''}`}><IconUser size={19} /><span>Mon profil</span></NavLink>
          <Button variant="subtle" color="red" leftSection={<IconLogout size={16} />} onClick={logout} style={{ alignSelf: 'flex-start' }}>Se déconnecter</Button>
        </Stack>
      </Drawer>

      <Search role={user!.role} pages={items.map(([path, label]) => [path, label] as [string, string])} opened={searchOpen} onOpen={openSearch} onClose={closeSearch} />
      <Guide role={user!.role} opened={guideOpen} onClose={() => setGuideOpen(false)} />
    </>
  );
}
