import { useCallback, useEffect, useState, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Search } from '../ui/search';
import { Guide } from '../ui/guide';
import { AppearanceControls } from '../ui/controls';
import { NavLink, useLocation } from 'react-router-dom';
import { Avatar, Button, Divider, Drawer, Menu, Stack, UnstyledButton } from '@mantine/core';
import {
  IconBell, IconBook, IconBriefcase, IconCalendarEvent, IconChecklist, IconChevronRight, IconDots, IconFileText, IconLayoutDashboard, IconLogout,
  IconMail, IconSearch, IconSend, IconSettings, IconUser, IconUsers,
} from '../ui/icons';
import { useApi } from '../lib/hooks';
import { isDemo } from '../lib/api';
import { fullName, initials } from '../lib/format';
import { useAuth, type Role } from './auth';
import { useNotifications } from './notifications';
import { useMessages } from './messages';

type Item = [path: string, labelKey: string, icon: typeof IconBell];

/** Main pages of each role, grouped the way people think about them. */
const NAV: Record<Role, [groupKey: string, Item[]][]> = {
  ETUDIANT: [['nav.studentSpace', [
    ['/', 'nav.home', IconLayoutDashboard], ['/offres', 'nav.offers', IconSearch],
    ['/candidatures', 'nav.applications', IconSend], ['/stage', 'nav.myInternship', IconFileText],
  ]]],
  ENTREPRISE: [['nav.companySpace', [['/', 'nav.offers', IconBriefcase], ['/candidatures', 'nav.candidates', IconUsers], ['/conventions', 'nav.conventions', IconFileText]]]],
  ENSEIGNANT: [['nav.teacherSpace', [['/', 'nav.interns', IconUsers], ['/jurys', 'nav.juries', IconCalendarEvent]]]],
  COORDINATEUR: [
    ['nav.steering', [['/', 'nav.overview', IconLayoutDashboard], ['/validations', 'nav.validations', IconChecklist], ['/soutenances', 'nav.defenses', IconCalendarEvent]]],
    ['nav.configuration', [['/administration', 'nav.management', IconSettings]]],
  ],
};
const SHARED: [groupKey: string, Item[]][] = [['nav.agendaAlerts', [
  ['/messages', 'nav.messages', IconMail],
  ['/agenda', 'nav.agenda', IconCalendarEvent],
  ['/notifications', 'nav.alerts', IconBell],
]]];

export default function Shell({ children }: { children: ReactNode }) {
  const { user, logout } = useAuth();
  const { t, i18n } = useTranslation();
  const { pathname, search } = useLocation();
  const { unreadCount, refreshCount } = useNotifications();
  const { unreadMessages, refreshUnreadMessages } = useMessages();
  const name = user!.raisonSociale || fullName(user);
  const roleLabel = t(`roles.${user!.role}`);
  const dateLocale = i18n.language === 'ar' ? 'ar-MA' : i18n.language === 'en' ? 'en-US' : 'fr-FR';
  const refs = useApi('/public/referentiels');
  const year = refs.data?.annees?.find((a: any) => a.active)?.libelle;
  const [searchOpen, setSearchOpen] = useState(false);
  const [guideOpen, setGuideOpen] = useState(false);
  const [moreOpen, setMoreOpen] = useState(false);
  const openSearch = useCallback(() => setSearchOpen(true), []);
  const closeSearch = useCallback(() => setSearchOpen(false), []);
  const groups = [...NAV[user!.role], ...SHARED];
  const items = groups.flatMap(([, list]) => list);
  const matched = items.find(([p]) => p === pathname);
  const pageName = matched ? t(matched[1]) : (pathname === '/compte' ? t('common.myProfile') : t('common.appName'));
  const demo = isDemo();

  useEffect(() => { refreshCount(); refreshUnreadMessages(); }, [pathname, refreshCount, refreshUnreadMessages]);
  useEffect(() => { window.scrollTo({ top: 0 }); }, [pathname]);

  const link = ([path, labelKey, Icon]: Item, key = path) => (
    <NavLink key={key} to={path} end={path === '/'} onClick={() => setMoreOpen(false)}
      className={({ isActive }) => `side-link${isActive ? ' active' : ''}`}>
      <Icon size={19} stroke={1.7} />
      <span>{t(labelKey)}</span>
      {path === '/notifications' && unreadCount > 0 && <span className="count">{unreadCount}</span>}
      {path === '/messages' && unreadMessages > 0 && <span className="count">{unreadMessages}</span>}
    </NavLink>
  );

  const accountMenu = (trigger: ReactNode) => (
    <Menu position="bottom-start" width={260} shadow="xl">
      <Menu.Target>{trigger}</Menu.Target>
      <Menu.Dropdown>
        <Menu.Label>{name} · {roleLabel}<br />{user!.email}</Menu.Label>
        <Menu.Item component={NavLink} to="/compte" leftSection={<IconUser size={16} />}>{t('common.myProfile')}</Menu.Item>
        <Menu.Divider />
        <Menu.Item color="red" onClick={logout} leftSection={<IconLogout size={16} />}>{t('common.logout')}</Menu.Item>
      </Menu.Dropdown>
    </Menu>
  );

  return (
    <>
      <aside className="side" aria-label={t('common.mainMenu')}>
        <NavLink to="/" className="side-brand">
          <img src="/ensa-logo.png" alt="" />
          <div><b>{t('common.appName')}</b><small>{t('common.school')}</small></div>
        </NavLink>
        <button type="button" className="side-search" onClick={openSearch}>
          <IconSearch size={16} /><span>{t('common.searchEllipsis')}</span><kbd>Ctrl K</kbd>
        </button>
        <nav className="side-nav">
          {groups.map(([groupKey, list]) => (
            <div key={groupKey}>
              <div className="side-label">{t(groupKey)}</div>
              {list.map((item) => link(item))}
            </div>
          ))}
        </nav>
        <div className="side-foot">
          <button type="button" className="side-link quiet" onClick={() => setGuideOpen(true)}>
            <IconBook size={19} stroke={1.7} /><span>{t('common.whereToFind')}</span>
          </button>
          {accountMenu(
            <UnstyledButton className="side-account" aria-label={t('common.accountMenu')}>
              <Avatar radius={12} size={36} variant="light" color="marine">{initials(name)}</Avatar>
              <div className="who"><b>{name}</b><small>{roleLabel}</small></div>
              <IconChevronRight size={16} className="flip-rtl" />
            </UnstyledButton>,
          )}
        </div>
      </aside>

      <header className="m-head">
        <NavLink to="/" className="side-brand">
          <img src="/ensa-logo.png" alt="" /><div><b>{t('common.appName')}</b></div>
        </NavLink>
        <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
          <button type="button" className="m-icon" onClick={openSearch} aria-label={t('common.search')}><IconSearch size={18} /></button>
          {accountMenu(
            <UnstyledButton className="m-icon" aria-label={t('common.accountMenu')} style={{ padding: 0 }}>
              <Avatar radius={12} size={36} variant="light" color="marine">{initials(name)}</Avatar>
            </UnstyledButton>,
          )}
        </div>
      </header>

      <main className="stage" key={pathname + search}>
        <div className="topbar">
          <div className="crumbs">
            <span>{roleLabel}</span><IconChevronRight size={13} className="flip-rtl" /><b>{pageName}</b>
          </div>
          <div className="topbar-end">
            {demo && <span className="chip"><i />{t('common.demoChip')}</span>}
            {year && <span className="chip"><i />{t('common.year')} {year}</span>}
            <span className="today">{new Date().toLocaleDateString(dateLocale, { weekday: 'long', day: 'numeric', month: 'long' })}</span>
            <AppearanceControls variant="app" />
          </div>
        </div>
        {children}
        <footer className="foot">{t('common.footer')}</footer>
      </main>

      <nav className="m-bar" aria-label={t('common.mainNav')}>
        {NAV[user!.role][0][1].map((item) => link(item, 'm' + item[0]))}
        <button type="button" className="side-link" onClick={() => setMoreOpen(true)} aria-label={t('common.morePages')}>
          <IconDots size={20} /><span>{t('common.more')}</span>
        </button>
      </nav>

      <Drawer opened={moreOpen} onClose={() => setMoreOpen(false)} position="bottom" size="auto" title={t('common.allMenu')} withCloseButton>
        <Stack gap={4}>
          {items.map((item) => link(item, 'd' + item[0]))}
          <Divider my={8} />
          <div style={{ padding: '4px 6px' }}><AppearanceControls variant="app" /></div>
          <button type="button" className="side-link" onClick={() => { setMoreOpen(false); setGuideOpen(true); }}><IconBook size={19} stroke={1.7} /><span>{t('common.whereToFind')}</span></button>
          <NavLink to="/compte" onClick={() => setMoreOpen(false)} className={({ isActive }) => `side-link${isActive ? ' active' : ''}`}><IconUser size={19} /><span>{t('common.myProfile')}</span></NavLink>
          <Button variant="subtle" color="red" leftSection={<IconLogout size={16} />} onClick={logout} style={{ alignSelf: 'flex-start' }}>{t('common.logout')}</Button>
        </Stack>
      </Drawer>

      <Search role={user!.role} pages={items.map(([path, labelKey]) => [path, t(labelKey)] as [string, string])} opened={searchOpen} onOpen={openSearch} onClose={closeSearch} />
      <Guide role={user!.role} opened={guideOpen} onClose={() => setGuideOpen(false)} />
    </>
  );
}
