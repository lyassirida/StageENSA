import React, { useEffect, useRef, useState } from 'react';
import { Download, Eye, Pencil, Upload } from 'lucide-react';
import api, { getErrorMessage } from '../api/client';
import { PdfPreviewModal } from '../components/ui/PdfPreviewModal';
import { StatusBadge } from '../components/StatusBadge';
import { enumLabel } from '../utils/labels';

type Profile = Record<string, any>;

interface Field {
  key: string;
  label: string;
  max: number;
  required?: boolean;
  wide?: boolean;
}

/** Editable fields per role. Limits match the backend validation rules. */
const EDITABLE: Record<string, { endpoint: string; fields: Field[] }> = {
  ETUDIANT: {
    endpoint: '/auth/profil/etudiant',
    fields: [
      { key: 'telephone', label: 'Téléphone', max: 30 },
      { key: 'liensProfessionnels', label: 'Liens professionnels', max: 500 },
      { key: 'competences', label: 'Compétences', max: 500, wide: true },
    ],
  },
  ENTREPRISE: {
    endpoint: '/auth/profil/entreprise',
    fields: [
      { key: 'responsable', label: 'Responsable RH', max: 120, required: true },
      { key: 'telephone', label: 'Téléphone', max: 30 },
      { key: 'secteur', label: 'Secteur', max: 100, required: true },
      { key: 'ville', label: 'Ville', max: 80, required: true },
      { key: 'adresse', label: 'Adresse', max: 250 },
      { key: 'siteWeb', label: 'Site web', max: 250 },
    ],
  },
  ENSEIGNANT: {
    endpoint: '/auth/profil/enseignant',
    fields: [
      { key: 'telephone', label: 'Téléphone', max: 30 },
      { key: 'departement', label: 'Département', max: 120 },
      { key: 'specialite', label: 'Spécialité', max: 150, wide: true },
    ],
  },
  COORDINATEUR: {
    endpoint: '/auth/profil/coordinateur',
    fields: [{ key: 'telephone', label: 'Téléphone', max: 30 }],
  },
};

/** Read-only account information per role. */
function accountRows(p: Profile): [string, React.ReactNode][] {
  const filiere = p.filiereCode ? `${p.filiereCode} · ${p.filiereLibelle}` : null;
  const rows: [string, React.ReactNode][] = [['Adresse e-mail', p.email], ['Rôle', enumLabel(p.role)]];
  if (p.role === 'ETUDIANT') {
    rows.push(['N° étudiant', p.numeroEtudiant], ['Filière', filiere],
      ['Année d’étude', `${p.anneeEtude}ème année`], ['Année universitaire', p.anneeLibelle]);
  }
  if (p.role === 'ENTREPRISE') {
    rows.push(['Raison sociale', p.raisonSociale], ['Nom enregistré', p.nom],
      ['Statut du compte', <StatusBadge status={p.validee ? 'VALIDEE' : 'EN_ATTENTE'} />]);
  }
  if (p.role === 'COORDINATEUR') rows.push(['Filière rattachée', filiere]);
  return rows;
}

export const AccountPage: React.FC = () => {
  const [profile, setProfile] = useState<Profile | null>(null);
  const [draft, setDraft] = useState<Record<string, string> | null>(null);
  const [busy, setBusy] = useState(false);
  const [preview, setPreview] = useState(false);
  const [msg, setMsg] = useState({ type: '', text: '' });
  const fileInput = useRef<HTMLInputElement>(null);

  const load = () => api.get('/auth/me').then((r) => setProfile(r.data));
  const fail = (err: unknown) => setMsg({ type: 'error', text: getErrorMessage(err) });

  useEffect(() => { load().catch(fail); }, []);

  if (!profile) {
    return msg.text
      ? <div className="alert alert-error">{msg.text}</div>
      : <div className="card">Chargement du profil...</div>;
  }

  const config = EDITABLE[profile.role];
  const name = profile.role === 'ENTREPRISE'
    ? profile.raisonSociale || profile.nom
    : `${profile.prenom || ''} ${profile.nom}`.trim();
  const initials = name.split(/\s+/).slice(0, 2).map((w: string) => w[0]).join('').toUpperCase();
  const cvName = `CV_${String(profile.numeroEtudiant || 'etudiant').replace(/[^a-zA-Z0-9_-]/g, '_')}.pdf`;

  const startEditing = () => {
    setMsg({ type: '', text: '' });
    setDraft(Object.fromEntries(config.fields.map((f) => [f.key, profile[f.key] || ''])));
  };

  const run = async (action: () => Promise<unknown>, success: string) => {
    setBusy(true);
    setMsg({ type: '', text: '' });
    try {
      await action();
      await load();
      setMsg({ type: 'success', text: success });
      return true;
    } catch (err) {
      fail(err);
      return false;
    } finally {
      setBusy(false);
    }
  };

  const save = async (e: React.FormEvent) => {
    e.preventDefault();
    if (await run(() => api.put(config.endpoint, draft), 'Profil mis à jour avec succès.')) setDraft(null);
  };

  const uploadCv = (file?: File) => {
    if (!file) return;
    const data = new FormData();
    data.append('file', file);
    run(() => api.post('/auth/profil/etudiant/cv', data), 'CV enregistré.');
  };

  const downloadCv = async () => {
    try {
      const res = await api.get('/auth/profil/etudiant/cv/download', { responseType: 'blob' });
      const url = URL.createObjectURL(res.data);
      const link = document.createElement('a');
      link.href = url;
      link.download = cvName;
      link.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      fail(err);
    }
  };

  return (
    <div className="account">
      <div className="page-hero">
        <div>
          <h2>Mon profil</h2>
          <p className="page-subtitle">Consultez et mettez à jour les informations de votre compte.</p>
        </div>
      </div>

      {msg.text && <div className={`alert alert-${msg.type}`} role="status">{msg.text}</div>}

      <section className="card account-id">
        <span className="account-avatar" aria-hidden="true">{initials}</span>
        <div>
          <h3>{name}</h3>
          <p>{enumLabel(profile.role)} · {profile.email}</p>
        </div>
      </section>

      <section className="card">
        <header className="account-head">
          <h3>Coordonnées</h3>
          {!draft && (
            <button type="button" className="btn btn-primary btn-sm" onClick={startEditing}>
              <Pencil size={14} /> Modifier
            </button>
          )}
        </header>

        {draft ? (
          <form onSubmit={save}>
            <div className="account-grid">
              {config.fields.map((f) => (
                <label key={f.key} className={`field ${f.wide ? 'wide' : ''}`}>
                  {f.label}
                  <input
                    className="input"
                    maxLength={f.max}
                    required={f.required}
                    value={draft[f.key]}
                    onChange={(e) => setDraft({ ...draft, [f.key]: e.target.value })}
                  />
                </label>
              ))}
            </div>
            <div className="account-actions">
              <button type="button" className="btn btn-outline" onClick={() => setDraft(null)} disabled={busy}>Annuler</button>
              <button className="btn btn-primary" disabled={busy}>{busy ? 'Enregistrement...' : 'Enregistrer'}</button>
            </div>
          </form>
        ) : (
          <dl className="account-grid">
            {config.fields.map((f) => (
              <div key={f.key} className={f.wide ? 'wide' : ''}>
                <dt>{f.label}</dt>
                <dd className={profile[f.key] ? '' : 'missing'}>{profile[f.key] || 'Non renseigné'}</dd>
              </div>
            ))}
          </dl>
        )}
      </section>

      {profile.role === 'ETUDIANT' && (
        <section className="card">
          <header className="account-head">
            <div>
              <h3>Curriculum vitae</h3>
              <p>{profile.cvDisponible ? 'Un CV au format PDF est enregistré.' : 'Aucun CV déposé.'}</p>
            </div>
            <div className="account-actions">
              {profile.cvDisponible && (
                <>
                  <button type="button" className="btn btn-outline btn-sm" onClick={() => setPreview(true)}><Eye size={14} /> Aperçu</button>
                  <button type="button" className="btn btn-outline btn-sm" onClick={downloadCv}><Download size={14} /> Télécharger</button>
                </>
              )}
              <button type="button" className="btn btn-primary btn-sm" onClick={() => fileInput.current?.click()} disabled={busy}>
                <Upload size={14} /> {profile.cvDisponible ? 'Remplacer' : 'Déposer un CV'}
              </button>
              <input ref={fileInput} type="file" accept=".pdf" hidden onChange={(e) => { uploadCv(e.target.files?.[0]); e.target.value = ''; }} />
            </div>
          </header>
        </section>
      )}

      <section className="card">
        <header className="account-head"><h3>Informations du compte</h3></header>
        <dl className="account-grid">
          {accountRows(profile).map(([label, value]) => (
            <div key={label}>
              <dt>{label}</dt>
              <dd>{value || '—'}</dd>
            </div>
          ))}
        </dl>
      </section>

      {profile.role === 'ETUDIANT' && (
        <PdfPreviewModal
          open={preview}
          title="Aperçu de mon CV"
          subtitle={name}
          previewUrl="/auth/profil/etudiant/cv/preview"
          downloadUrl="/auth/profil/etudiant/cv/download"
          downloadFilename={cvName}
          onClose={() => setPreview(false)}
        />
      )}
    </div>
  );
};
