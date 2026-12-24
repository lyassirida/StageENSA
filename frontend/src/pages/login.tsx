import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useComputedColorScheme, useMantineColorScheme } from '@mantine/core';
import { IconArrowRight, IconBook, IconBuilding, IconMoon, IconSchool, IconShieldCheck, IconSun } from '../ui/icons';
import { useApi } from '../lib/hooks';
import { useAuth, type Role } from '../app/auth';
import './login.css';

const ROLES: Record<Role, { label: string; placeholder: string; Icon: typeof IconBook }> = {
  ETUDIANT: { label: 'Étudiant', placeholder: 'etudiant@ensa.ma', Icon: IconSchool },
  ENTREPRISE: { label: 'Entreprise', placeholder: 'rh@entreprise.ma', Icon: IconBuilding },
  ENSEIGNANT: { label: 'Enseignant', placeholder: 'enseignant@ensa.ma', Icon: IconBook },
  COORDINATEUR: { label: 'Coordinateur', placeholder: 'coordinateur@ensa.ma', Icon: IconShieldCheck },
};

export function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const { setColorScheme } = useMantineColorScheme();
  const theme = useComputedColorScheme('dark', { getInitialValueInEffect: false });
  const setTheme = (value: 'light' | 'dark') => setColorScheme(value);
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
            <img src="/ensa-logo.png" alt="ENSA Khouribga" className="ol-brand-emblem" />
            <div>
              <div className="ol-brand-name">StageENSA</div>
              <div style={{ fontSize: 11, letterSpacing: '0.06em', color: 'var(--ink-muted)' }}>ENSA KHOURIBGA · USMS</div>
            </div>
          </div>

          <div className="ol-role-switcher" role="tablist" aria-label="Choisir un profil">
            {(Object.keys(ROLES) as Role[]).map((key) => {
              const { Icon, label } = ROLES[key];
              return (
                <button key={key} type="button" role="tab" aria-selected={role === key}
                  className={`ol-role-tab ${role === key ? 'ol-active' : ''}`} onClick={() => setRole(key)}>
                  <Icon size={15} />
                  <span>{label}</span>
                </button>
              );
            })}
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 7, flexShrink: 0 }}>
            <div className="ol-ws-theme-switch" role="group" aria-label="Thème de la page">
              {([['light', 'Mode clair', IconSun], ['dark', 'Mode sombre', IconMoon]] as const).map(([value, label, Icon]) => (
                <button key={value} type="button" title={label} aria-label={label} aria-pressed={theme === value}
                  className={`ol-ws-theme-option ${theme === value ? 'ol-active' : ''}`} onClick={() => setTheme(value)}>
                  <Icon size={13} />
                </button>
              ))}
            </div>
            <Link to="/register" className="ol-btn ol-btn-primary ol-btn-sm">Créer un compte</Link>
          </div>
        </header>

        <div className="ol-hero-body">
          <section className="ol-stagger">
            <span className="ol-auth-editorial-kicker">Plateforme Stages &amp; PFE · 2026–2027</span>
            <h1 className="ol-hero-headline">Stages &amp; PFE.<br />Pilotés avec rigueur.</h1>
            <p className="ol-hero-sub">
              Centralisez les offres entreprises, candidatures, conventions PDF officielles, suivi pédagogique et soutenances sans friction.
            </p>
            <div className="ol-hero-metrics">
              {([['Étudiants inscrits', refs.data?.etudiantsCount], ['Offres enregistrées', refs.data?.offresCount], ['Filières actives', refs.data?.filieres?.length]] as const).map(([label, value]) => (
                <div key={label} className="ol-hero-metric-pill">
                  <div className="ol-hero-metric-val">{value ?? 0}</div>
                  <div className="ol-hero-metric-lbl">{label}</div>
                </div>
              ))}
            </div>
          </section>

          <section className="ol-auth-panel">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 17.5 }}>
              <h2 style={{ fontSize: 19.6 }}>Connexion</h2>
              <span className="ol-brand-role-tag">{ROLES[role].label}</span>
            </div>
            {error && <div className="ol-alert ol-alert-error" role="alert">{error}</div>}
            <form onSubmit={submit}>
              <div className="ol-form-group">
                <label className="ol-form-label" htmlFor="email">Adresse e-mail</label>
                <input id="email" className="ol-input" type="email" autoComplete="email" required
                  placeholder={ROLES[role].placeholder} value={email} onChange={(e) => setEmail(e.target.value)} />
              </div>
              <div className="ol-form-group">
                <label className="ol-form-label" htmlFor="password">Mot de passe</label>
                <input id="password" className="ol-input" type="password" autoComplete="current-password" required
                  placeholder="••••••••" value={password} onChange={(e) => setPassword(e.target.value)} />
              </div>
              <button className="ol-btn ol-btn-primary" style={{ width: '100%', justifyContent: 'center', marginTop: 5.6 }} disabled={busy}>
                {busy ? 'Connexion...' : 'Accéder à mon espace'}
                <IconArrowRight size={15} />
              </button>
            </form>
            <p style={{ textAlign: 'center', marginTop: 16.8, fontSize: 11.76, color: 'var(--ink-muted)' }}>
              Nouveau compte ?{' '}
              <Link to="/register" style={{ color: 'var(--cyan)', fontWeight: 600, textDecoration: 'none' }}>
                Inscription Étudiant / Entreprise
              </Link>
            </p>
          </section>
        </div>
      </div>
    </div>
  );
}
