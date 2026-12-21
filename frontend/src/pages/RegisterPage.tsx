import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import api, { getErrorMessage } from '../api/client';
import { ThemeToggle } from '../components/ui/ThemeToggle';

interface Filiere { id: number; code: string; libelle: string; }

export const RegisterPage: React.FC = () => {
  const navigate = useNavigate();
  const [type, setType] = useState<'ETUDIANT' | 'ENTREPRISE'>('ETUDIANT');
  const [filieres, setFilieres] = useState<Filiere[]>([]);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const [form, setForm] = useState({
    email: '', password: '', nom: '', prenom: '', telephone: '',
    numeroEtudiant: '', filiereId: '', anneeEtude: '5',
    raisonSociale: '', secteur: '', ville: '', responsable: '', adresse: '', siteWeb: ''
  });

  useEffect(() => {
    api.get('/public/referentiels').then((res) => {
      setFilieres(res.data.filieres);
      if (res.data.filieres.length > 0) {
        setForm((f) => ({ ...f, filiereId: String(res.data.filieres[0].id) }));
      }
    });
  }, []);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      if (type === 'ETUDIANT') {
        const res = await api.post('/auth/register/etudiant', {
          email: form.email, password: form.password, nom: form.nom, prenom: form.prenom,
          telephone: form.telephone, numeroEtudiant: form.numeroEtudiant,
          filiereId: Number(form.filiereId), anneeEtude: Number(form.anneeEtude),
        });
        setSuccess(res.data?.message || 'Inscription enregistrée. Votre compte étudiant est en attente de validation par le coordinateur de votre filière.');
      } else {
        await api.post('/auth/register/entreprise', {
          email: form.email, password: form.password, nom: form.nom, prenom: form.prenom,
          telephone: form.telephone, raisonSociale: form.raisonSociale, secteur: form.secteur,
          ville: form.ville, responsable: form.responsable, adresse: form.adresse, siteWeb: form.siteWeb,
        });
        setSuccess('Inscription réussie ! Votre compte entreprise est en attente de validation par le coordinateur.');
        setTimeout(() => navigate('/login'), 1500);
      }
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  return (
    <div className="hero-auth-page">
      <header className="hero-topbar">
        <Link to="/login" className="brand-cluster">
          <img src="/ensa-logo.png" alt="ENSA Khouribga" className="brand-emblem" />
          <div>
            <div className="brand-name">StageENSA</div>
            <div style={{ fontSize: '0.7rem', color: 'var(--ink-muted)' }}>INSCRIPTION PLATEFORME</div>
          </div>
        </Link>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexShrink: 0 }}>
          <ThemeToggle />
          <Link to="/login" className="btn btn-outline btn-sm">Déjà inscrit ? Connexion</Link>
        </div>
      </header>

      <div className="hero-body">
        <section className="stagger">
          <span className="auth-editorial-kicker">Ouverture des comptes · 2026–2027</span>
          <h1 className="hero-headline">
            Créez votre<br />
            accès StageENSA.
          </h1>
          <p className="hero-sub">
            Les comptes étudiants et entreprises sont soumis à validation par le coordinateur avant la première connexion.
          </p>
        </section>

        <section className="auth-panel">
          <div className="tab-bar" style={{ width: '100%', display: 'grid', gridTemplateColumns: '1fr 1fr' }}>
            <button type="button" className={`tab-btn ${type === 'ETUDIANT' ? 'active' : ''}`} onClick={() => setType('ETUDIANT')}>Étudiant</button>
            <button type="button" className={`tab-btn ${type === 'ENTREPRISE' ? 'active' : ''}`} onClick={() => setType('ENTREPRISE')}>Entreprise</button>
          </div>

          {error && <div className="alert alert-error">{error}</div>}
          {success && <div className="alert alert-success">{success}</div>}

          <form onSubmit={handleSubmit}>
            {type === 'ETUDIANT' ? (
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Prénom</label>
                  <input className="input" value={form.prenom} onChange={(e) => setForm({ ...form, prenom: e.target.value })} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Nom</label>
                  <input className="input" value={form.nom} onChange={(e) => setForm({ ...form, nom: e.target.value })} required />
                </div>
              </div>
            ) : (
              <div className="form-group">
                <label className="form-label">Nom</label>
                <input className="input" value={form.nom} onChange={(e) => setForm({ ...form, nom: e.target.value })} required />
              </div>
            )}
            <div className="grid grid-2">
              <div className="form-group">
                <label className="form-label">Email</label>
                <input className="input" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
              </div>
              <div className="form-group">
                <label className="form-label">Mot de passe</label>
                <input className="input" type="password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} required />
              </div>
            </div>

            {type === 'ETUDIANT' ? (
              <>
                <div className="form-group">
                  <label className="form-label">Numéro d'étudiant</label>
                  <input className="input" value={form.numeroEtudiant} onChange={(e) => setForm({ ...form, numeroEtudiant: e.target.value })} required />
                </div>
                <div className="grid grid-2">
                  <div className="form-group">
                    <label className="form-label">Filière</label>
                    <select className="select" value={form.filiereId} onChange={(e) => setForm({ ...form, filiereId: e.target.value })}>
                      {filieres.map((f) => <option key={f.id} value={f.id}>{f.code} — {f.libelle}</option>)}
                    </select>
                  </div>
                  <div className="form-group">
                    <label className="form-label">Année d'étude</label>
                    <select className="select" value={form.anneeEtude} onChange={(e) => setForm({ ...form, anneeEtude: e.target.value })}>
                      <option value="3">3ème année</option>
                      <option value="4">4ème année</option>
                      <option value="5">5ème année (PFE)</option>
                    </select>
                  </div>
                </div>
              </>
            ) : (
              <>
                <div className="grid grid-2">
                  <div className="form-group">
                    <label className="form-label">Raison sociale</label>
                    <input className="input" value={form.raisonSociale} onChange={(e) => setForm({ ...form, raisonSociale: e.target.value })} required />
                  </div>
                  <div className="form-group">
                    <label className="form-label">Secteur</label>
                    <input className="input" value={form.secteur} onChange={(e) => setForm({ ...form, secteur: e.target.value })} required />
                  </div>
                </div>
                <div className="grid grid-2">
                  <div className="form-group">
                    <label className="form-label">Ville</label>
                    <input className="input" value={form.ville} onChange={(e) => setForm({ ...form, ville: e.target.value })} required />
                  </div>
                  <div className="form-group">
                    <label className="form-label">Responsable RH</label>
                    <input className="input" value={form.responsable} onChange={(e) => setForm({ ...form, responsable: e.target.value })} required />
                  </div>
                </div>
              </>
            )}

            <button className="btn btn-primary" style={{ width: '100%', justifyContent: 'center' }}>Valider l'inscription</button>
          </form>
        </section>
      </div>
    </div>
  );
};
