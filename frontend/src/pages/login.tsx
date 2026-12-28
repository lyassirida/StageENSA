import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useComputedColorScheme } from '@mantine/core';
import { IconArrowRight, IconBook, IconBuilding, IconSchool, IconShieldCheck } from '../ui/icons';
import { AppearanceControls } from '../ui/controls';
import { useApi } from '../lib/hooks';
import { useAuth, type Role } from '../app/auth';
import './login.css';

const ROLES: Record<Role, { placeholder: string; Icon: typeof IconBook }> = {
  ETUDIANT: { placeholder: 'etudiant@ensa.ma', Icon: IconSchool },
  ENTREPRISE: { placeholder: 'rh@entreprise.ma', Icon: IconBuilding },
  ENSEIGNANT: { placeholder: 'enseignant@ensa.ma', Icon: IconBook },
  COORDINATEUR: { placeholder: 'coordinateur@ensa.ma', Icon: IconShieldCheck },
};

export function Login() {
  const { login } = useAuth();
  const { t } = useTranslation();
  const navigate = useNavigate();
  const theme = useComputedColorScheme('dark', { getInitialValueInEffect: false });
  const [role, setRole] = useState<Role>('ETUDIANT');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const refs = useApi('/public/referentiels');

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      await login(email.trim(), password, role);
      navigate('/');
    } catch (err) {
      setError((err as Error).message);
      setBusy(false);
    }
  };

  return (
    <div className="ol" data-theme={theme}>
      <div className="ol-hero-auth-page">
        <header className="ol-hero-topbar">
          <div className="ol-brand-cluster">
            <img src="/ensa-logo.png" alt={t('common.school')} className="ol-brand-emblem" />
            <div>
              <div className="ol-brand-name">{t('common.appName')}</div>
              <div style={{ fontSize: 11, letterSpacing: '0.06em', color: 'var(--ink-muted)' }}>{t('common.schoolFull')}</div>
            </div>
          </div>

          <div className="ol-role-switcher" role="tablist" aria-label={t('login.chooseProfile')}>
            {(Object.keys(ROLES) as Role[]).map((key) => {
              const { Icon } = ROLES[key];
              return (
                <button key={key} type="button" role="tab" aria-selected={role === key}
                  className={`ol-role-tab ${role === key ? 'ol-active' : ''}`} onClick={() => setRole(key)}>
                  <Icon size={15} />
                  <span>{t(`roles.${key}`)}</span>
                </button>
              );
            })}
          </div>

          <div className="ol-topbar-actions">
            <AppearanceControls variant="login" />
            <Link to="/register" className="ol-btn ol-btn-primary ol-btn-sm">{t('login.createAccount')}</Link>
          </div>
        </header>

        <div className="ol-hero-body">
          <section className="ol-stagger">
            <span className="ol-auth-editorial-kicker">{t('login.kicker')}</span>
            <h1 className="ol-hero-headline">{t('login.headlineLine1')}<br />{t('login.headlineLine2')}</h1>
            <p className="ol-hero-sub">{t('login.subtitle')}</p>
            <div className="ol-hero-metrics">
              {([
                [t('login.statStudents'), refs.data?.etudiantsCount],
                [t('login.statOffers'), refs.data?.offresCount],
                [t('login.statFields'), refs.data?.filieres?.length],
              ] as const).map(([label, value]) => (
                <div key={label} className="ol-hero-metric-pill">
                  <div className="ol-hero-metric-val">{value ?? 0}</div>
                  <div className="ol-hero-metric-lbl">{label}</div>
                </div>
              ))}
            </div>
          </section>

          <section className="ol-auth-panel">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 17.5 }}>
              <h2 style={{ fontSize: 19.6 }}>{t('login.title')}</h2>
              <span className="ol-brand-role-tag">{t(`roles.${role}`)}</span>
            </div>
            {error && <div className="ol-alert ol-alert-error" role="alert">{error}</div>}
            <form onSubmit={submit}>
              <div className="ol-form-group">
                <label className="ol-form-label" htmlFor="email">{t('login.email')}</label>
                <input id="email" className="ol-input" type="email" autoComplete="email" required
                  placeholder={ROLES[role].placeholder} value={email} onChange={(e) => setEmail(e.target.value)} />
              </div>
              <div className="ol-form-group">
                <label className="ol-form-label" htmlFor="password">{t('login.password')}</label>
                <input id="password" className="ol-input" type="password" autoComplete="current-password" required
                  placeholder="••••••••" value={password} onChange={(e) => setPassword(e.target.value)} />
              </div>
              <button className="ol-btn ol-btn-primary" style={{ width: '100%', justifyContent: 'center', marginTop: 5.6 }} disabled={busy}>
                {busy ? t('login.submitting') : t('login.submit')}
                <IconArrowRight size={15} className="flip-rtl" />
              </button>
            </form>
            <p style={{ textAlign: 'center', marginTop: 16.8, fontSize: 11.76, color: 'var(--ink-muted)' }}>
              {t('login.newAccount')}{' '}
              <Link to="/register" style={{ color: 'var(--cyan)', fontWeight: 600, textDecoration: 'none' }}>
                {t('login.registerLink')}
              </Link>
            </p>
          </section>
        </div>
      </div>
    </div>
  );
}
