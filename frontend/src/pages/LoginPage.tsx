import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight, BookOpen, Building2, GraduationCap, ShieldCheck } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { ThemeToggle } from '../components/ui/ThemeToggle';
import api, { getErrorMessage } from '../api/client';

const ROLE_HOME: Record<string, string> = {
  ETUDIANT: '/etudiant',
  ENTREPRISE: '/entreprise',
  ENSEIGNANT: '/enseignant',
  COORDINATEUR: '/coordinateur',
};

const ROLE_META: Record<string, { label: string; placeholder: string; icon: React.ReactNode }> = {
  ETUDIANT: { label: 'Étudiant', placeholder: 'etudiant@ensa.ma', icon: <GraduationCap size={15} /> },
  ENTREPRISE: { label: 'Entreprise', placeholder: 'rh@entreprise.ma', icon: <Building2 size={15} /> },
  ENSEIGNANT: { label: 'Enseignant', placeholder: 'enseignant@ensa.ma', icon: <BookOpen size={15} /> },
  COORDINATEUR: { label: 'Coordinateur', placeholder: 'coordinateur@ensa.ma', icon: <ShieldCheck size={15} /> },
};

export const LoginPage: React.FC = () => {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [selectedRole, setSelectedRole] = useState<'ETUDIANT' | 'ENTREPRISE' | 'ENSEIGNANT' | 'COORDINATEUR'>('ETUDIANT');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [stats, setStats] = useState({ etudiantsCount: 0, offresCount: 0, filieresCount: 0 });

  useEffect(() => {
    api.get('/public/referentiels')
      .then((res) => {
        setStats({
          etudiantsCount: res.data.etudiantsCount ?? 0,
          offresCount: res.data.offresCount ?? 0,
          filieresCount: res.data.filieres?.length ?? 0,
        });
      })
      .catch(() => {});
  }, []);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const user = await login(email, password, selectedRole);
      navigate(ROLE_HOME[user.role] || '/');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="hero-auth-page">
      <header className="hero-topbar">
        <div className="brand-cluster">
          <img src="/ensa-logo.png" alt="ENSA Khouribga" className="brand-emblem" />
          <div>
            <div className="brand-name">StageENSA</div>
            <div style={{ fontSize: '0.7rem', color: 'var(--ink-muted)' }}>ENSA KHOURIBGA · USMS</div>
          </div>
        </div>

        <div className="role-switcher" role="tablist" aria-label="Choisir un profil">
          {(Object.keys(ROLE_META) as Array<keyof typeof ROLE_META>).map((roleKey) => (
            <button
              key={roleKey}
              type="button"
              role="tab"
              aria-selected={selectedRole === roleKey}
              className={`role-tab ${selectedRole === roleKey ? 'active' : ''}`}
              onClick={() => setSelectedRole(roleKey as any)}
            >
              {ROLE_META[roleKey].icon}
              <span>{ROLE_META[roleKey].label}</span>
            </button>
          ))}
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexShrink: 0 }}>
          <ThemeToggle />
          <Link to="/register" className="btn btn-primary btn-sm">Créer un compte</Link>
        </div>
      </header>

      <div className="hero-body">
        <section className="stagger">
          <span className="auth-editorial-kicker">Plateforme Stages &amp; PFE · 2026–2027</span>
          <h1 className="hero-headline">
            Stages &amp; PFE.<br />
            Pilotés avec rigueur.
          </h1>
          <p className="hero-sub">
            Centralisez les offres entreprises, candidatures, conventions PDF officielles, suivi pédagogique et soutenances sans friction.
          </p>

          <div className="hero-metrics">
            <div className="hero-metric-pill">
              <div className="hero-metric-val">{stats.etudiantsCount}</div>
              <div className="hero-metric-lbl">Étudiants inscrits</div>
            </div>
            <div className="hero-metric-pill">
              <div className="hero-metric-val">{stats.offresCount}</div>
              <div className="hero-metric-lbl">Offres enregistrées</div>
            </div>
            <div className="hero-metric-pill">
              <div className="hero-metric-val">{stats.filieresCount}</div>
              <div className="hero-metric-lbl">Filières actives</div>
            </div>
          </div>
        </section>

        <section className="auth-panel">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.25rem' }}>
            <h2 style={{ fontSize: '1.4rem' }}>Connexion</h2>
            <span className="brand-role-tag">{ROLE_META[selectedRole].label}</span>
          </div>

          {error && <div className="alert alert-error">{error}</div>}

          <form onSubmit={handleSubmit}>
            <div className="form-group">
              <label className="form-label">Adresse e-mail</label>
              <input className="input" type="email" placeholder={ROLE_META[selectedRole].placeholder} value={email} onChange={(e) => setEmail(e.target.value)} required />
            </div>
            <div className="form-group">
              <label className="form-label">Mot de passe</label>
              <input className="input" type="password" placeholder="••••••••" value={password} onChange={(e) => setPassword(e.target.value)} required />
            </div>
            <button className="btn btn-primary" style={{ width: '100%', justifyContent: 'center', marginTop: '0.4rem' }} disabled={loading}>
              {loading ? 'Connexion...' : 'Accéder à mon espace'}
              <ArrowRight size={15} />
            </button>
          </form>

          <p style={{ textAlign: 'center', marginTop: '1.2rem', fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
            Nouveau compte ?{' '}
            <Link to="/register" style={{ color: 'var(--cyan)', fontWeight: 600, textDecoration: 'none' }}>
              Inscription Étudiant / Entreprise
            </Link>
          </p>
        </section>
      </div>
    </div>
  );
};
