import { useEffect, useState, type ReactNode } from 'react';
import {
  IconBell, IconBriefcase, IconCalendarEvent, IconChecklist, IconFileText, IconLayoutDashboard, IconSchool, IconSearch,
  IconSend, IconSettings, IconUser, IconUsers,
} from './icons';

/** Each section of the app has its own colours, symbol and header pattern. */
export interface Theme { key: string; a: string; b: string; icon: typeof IconBell; art: 'rings' | 'grid' | 'waves' | 'bars' | 'orbit' | 'dots' }

const t = (key: string, a: string, b: string, icon: Theme['icon'], art: Theme['art']): Theme => ({ key, a, b, icon, art });

export function sectionFor(role: string, path: string): Theme {
  if (path.startsWith('/notifications')) return t('notifications', '#d946ef', '#7c3aed', IconBell, 'rings');
  if (path.startsWith('/compte')) return t('profile', '#f97362', '#d946a0', IconUser, 'orbit');
  if (path.startsWith('/offres')) return t('offers', '#0ea5c6', '#10b981', IconSearch, 'orbit');
  if (path.startsWith('/candidatures')) return t('applications', '#ec4899', '#8b5cf6', IconSend, 'waves');
  if (path.startsWith('/stage')) return t('internship', '#10b981', '#84cc16', IconSchool, 'rings');
  if (path.startsWith('/validations')) return t('validations', '#f59e0b', '#f97316', IconChecklist, 'grid');
  if (path.startsWith('/soutenances') || path.startsWith('/jurys')) return t('defenses', '#f43f5e', '#f97362', IconCalendarEvent, 'dots');
  if (path.startsWith('/administration')) return t('admin', '#3b82f6', '#6366f1', IconSettings, 'grid');
  if (path.startsWith('/conventions')) return t('conventions', '#14b8a6', '#3b82f6', IconFileText, 'bars');
  if (role === 'ENTREPRISE') return t('jobs', '#f59e0b', '#ec4899', IconBriefcase, 'bars');
  if (role === 'ENSEIGNANT') return t('students', '#06b6d4', '#6366f1', IconUsers, 'waves');
  return t('home', '#8b5cf6', '#06b6d4', IconLayoutDashboard, 'orbit');
}

export function Art({ kind }: { kind: Theme['art'] }) {
  const stroke = { fill: 'none', stroke: 'white', strokeWidth: 1.5 };
  return (
    <svg className={`hero-art ${kind}`} viewBox="0 0 400 200" preserveAspectRatio="xMaxYMid slice" aria-hidden="true">
      {kind === 'rings' && [30, 58, 86, 114, 142].map((r, i) => <circle key={r} cx="300" cy="100" r={r} {...stroke} opacity={0.5 - i * 0.08} />)}
      {kind === 'orbit' && <g>
        {[0, 60, 120].map((d) => <ellipse key={d} cx="300" cy="100" rx="120" ry="44" transform={`rotate(${d} 300 100)`} {...stroke} opacity="0.3" />)}
        <g className="spin"><circle cx="420" cy="100" r="7" fill="white" /><circle cx="240" cy="204" r="5" fill="white" opacity="0.7" /></g>
      </g>}
      {kind === 'waves' && [0, 1, 2, 3, 4].map((i) => <path key={i} className="drift" style={{ animationDelay: `${-i}s` }} d={`M0 ${70 + i * 24} Q 100 ${30 + i * 24} 200 ${70 + i * 24} T 400 ${70 + i * 24} T 600 ${70 + i * 24}`} {...stroke} opacity={0.4 - i * 0.05} />)}
      {kind === 'grid' && Array.from({ length: 40 }, (_, i) => <rect key={i} className="blink" style={{ animationDelay: `${(i * 7) % 23 / 6}s` }} x={190 + (i % 8) * 28} y={20 + Math.floor(i / 8) * 34} width="20" height="24" rx="6" fill="white" />)}
      {kind === 'bars' && [50, 90, 70, 130, 100, 160, 125, 180].map((h, i) => <rect key={i} className="rise" style={{ animationDelay: `${i * 0.08}s` }} x={190 + i * 27} y={200 - h} width="17" height={h} rx="8" fill="white" opacity="0.22" />)}
      {kind === 'dots' && Array.from({ length: 60 }, (_, i) => <circle key={i} className="blink" style={{ animationDelay: `${(i * 11) % 29 / 8}s` }} cx={180 + (i % 10) * 23} cy={25 + Math.floor(i / 10) * 30} r="4.5" fill="white" />)}
    </svg>
  );
}

export function CountUp({ value, suffix = '' }: { value: number; suffix?: string }) {
  const [shown, setShown] = useState(0);
  useEffect(() => {
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) { setShown(value); return; }
    let frame = 0;
    const start = performance.now();
    const tick = (now: number) => {
      const k = Math.min(1, (now - start) / 900);
      setShown(Math.round(value * (1 - (1 - k) ** 3)));
      if (k < 1) frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [value]);
  return <>{shown}{suffix}</>;
}

/** Half-circle gauge that sweeps into place. */
export function Gauge({ value, children }: { value: number; children: ReactNode }) {
  return (
    <div className="gauge">
      <svg viewBox="0 0 220 120" aria-hidden="true">
        <defs><linearGradient id="gauge-g"><stop offset="0" stopColor="var(--a)" /><stop offset="1" stopColor="var(--b)" /></linearGradient></defs>
        <path d="M14 110 A96 96 0 0 1 206 110" fill="none" stroke="rgba(255,255,255,.08)" strokeWidth="18" strokeLinecap="round" />
        <path className="sweep" d="M14 110 A96 96 0 0 1 206 110" fill="none" stroke="url(#gauge-g)" strokeWidth="18" strokeLinecap="round"
          pathLength="100" strokeDasharray={`${value} 200`} />
      </svg>
      <div className="gauge-label">{children}</div>
    </div>
  );
}
