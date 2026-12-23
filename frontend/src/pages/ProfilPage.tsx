import { enumLabel } from '../utils/labels';
import React, { useEffect, useState } from 'react';
import { Download, Eye } from 'lucide-react';
import api, { getErrorMessage } from '../api/client';
import { PdfPreviewModal } from '../components/ui/PdfPreviewModal';
import { StatusBadge } from '../components/StatusBadge';

interface ProfileData {
  id: number;
  email: string;
  nom: string;
  prenom?: string;
  telephone?: string;
  role: 'ETUDIANT' | 'ENTREPRISE' | 'ENSEIGNANT' | 'COORDINATEUR';
  numeroEtudiant?: string;
  filiereCode?: string;
  filiereLibelle?: string;
  anneeEtude?: number;
  anneeLibelle?: string;
  competences?: string;
  liensProfessionnels?: string;
  cvDisponible?: boolean;
  raisonSociale?: string;
  secteur?: string;
  ville?: string;
  responsable?: string;
  adresse?: string;
  siteWeb?: string;
  validee?: boolean;
  departement?: string;
  specialite?: string;
}

const ROLE_META: Record<ProfileData['role'], { kicker: string; title: string; section: string }> = {
  ETUDIANT: { kicker: 'Identité académique', title: 'Mon Profil Étudiant', section: 'Informations professionnelles' },
  ENTREPRISE: { kicker: 'Compte partenaire', title: 'Mon Profil Entreprise', section: 'Coordonnées et informations éditables' },
  ENSEIGNANT: { kicker: 'Corps professoral', title: 'Mon Profil Enseignant', section: 'Coordonnées et rattachement académique' },
  COORDINATEUR: { kicker: 'Gouvernance filière', title: 'Mon Profil Coordinateur', section: 'Coordonnées de contact' },
};

export const ProfilPage: React.FC = () => {
  const [profil, setProfil] = useState<ProfileData | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [downloadingCv, setDownloadingCv] = useState(false);
  const [previewOpen, setPreviewOpen] = useState(false);
  const [msg, setMsg] = useState<{ type: '' | 'success' | 'error'; text: string }>({ type: '', text: '' });

  const [telephone, setTelephone] = useState('');
  const [competences, setCompetences] = useState('');
  const [liens, setLiens] = useState('');
  const [cvFile, setCvFile] = useState<File | null>(null);

  const [responsable, setResponsable] = useState('');
  const [secteur, setSecteur] = useState('');
  const [ville, setVille] = useState('');
  const [adresse, setAdresse] = useState('');
  const [siteWeb, setSiteWeb] = useState('');

  const [departement, setDepartement] = useState('');
  const [specialite, setSpecialite] = useState('');

  const hydrateForm = (data: ProfileData) => {
    setProfil(data);
    setTelephone(data.telephone || '');
    setCompetences(data.competences || '');
    setLiens(data.liensProfessionnels || '');
    setResponsable(data.responsable || '');
    setSecteur(data.secteur || '');
    setVille(data.ville || '');
    setAdresse(data.adresse || '');
    setSiteWeb(data.siteWeb || '');
    setDepartement(data.departement || '');
    setSpecialite(data.specialite || '');
  };

  const fetchProfile = async () => {
    try {
      const res = await api.get<ProfileData>('/auth/me');
      hydrateForm(res.data);
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchProfile();
  }, []);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!profil) return;
    setMsg({ type: '', text: '' });
    setSaving(true);
    try {
      if (profil.role === 'ETUDIANT') {
        await api.put('/auth/profil/etudiant', {
          telephone,
          competences,
          liensProfessionnels: liens,
        });
        if (cvFile) {
          const fd = new FormData();
          fd.append('file', cvFile);
          await api.post('/auth/profil/etudiant/cv', fd);
          setCvFile(null);
        }
      } else if (profil.role === 'ENTREPRISE') {
        await api.put('/auth/profil/entreprise', {
          telephone,
          responsable,
          secteur,
          ville,
          adresse,
          siteWeb,
        });
      } else if (profil.role === 'ENSEIGNANT') {
        await api.put('/auth/profil/enseignant', {
          telephone,
          departement,
          specialite,
        });
      } else if (profil.role === 'COORDINATEUR') {
        await api.put('/auth/profil/coordinateur', { telephone });
      }
      await fetchProfile();
      setMsg({ type: 'success', text: 'Profil mis à jour avec succès.' });
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    } finally {
      setSaving(false);
    }
  };

  const handleDownloadCv = async () => {
    if (!profil?.cvDisponible) return;
    setDownloadingCv(true);
    setMsg({ type: '', text: '' });
    try {
      const res = await api.get('/auth/profil/etudiant/cv/download', { responseType: 'blob' });
      const pdfBlob = res.data.type === 'application/pdf'
        ? res.data
        : new Blob([res.data], { type: 'application/pdf' });
      const url = URL.createObjectURL(pdfBlob);
      const safeNum = (profil.numeroEtudiant || 'etudiant').replace(/[^a-zA-Z0-9_-]/g, '_');
      const a = document.createElement('a');
      a.href = url;
      a.download = `CV_${safeNum}.pdf`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    } catch (err: any) {
      if (err?.response?.status === 401) {
        setMsg({ type: 'error', text: 'Votre session a expiré. Veuillez vous reconnecter.' });
      } else {
        setMsg({ type: 'error', text: getErrorMessage(err) });
      }
    } finally {
      setDownloadingCv(false);
    }
  };

  if (loading) {
    return <div className="surface-panel" style={{ color: 'var(--ink-muted)' }}>Chargement du profil...</div>;
  }

  if (!profil) {
    return (
      <div className="alert alert-error">
        {msg.text || 'Impossible de charger votre profil.'}
      </div>
    );
  }

  const meta = ROLE_META[profil.role];
  const displayName = profil.role === 'ENTREPRISE'
    ? (profil.raisonSociale || profil.nom)
    : `${profil.prenom || ''} ${profil.nom}`.trim();
  const initials = profil.role === 'ENTREPRISE'
    ? (profil.raisonSociale || profil.nom || 'E').slice(0, 2).toUpperCase()
    : `${profil.prenom?.[0] || ''}${profil.nom?.[0] || ''}`.toUpperCase() || 'U';
  const safeNum = (profil.numeroEtudiant || 'etudiant').replace(/[^a-zA-Z0-9_-]/g, '_');

  return (
    <div>
      <div className="page-hero">
        <div>
          <div className="page-kicker">{meta.kicker}</div>
          <h2>{meta.title}</h2>
        </div>
      </div>

      {msg.text && <div className={`alert alert-${msg.type === 'error' ? 'error' : 'success'}`}>{msg.text}</div>}

      <div className="split-catalogue">
        <aside className="surface-panel">
          <div
            style={{
              width: 52,
              height: 52,
              borderRadius: 'var(--radius-md)',
              fontSize: '1.15rem',
              marginBottom: '1rem',
              display: 'grid',
              placeItems: 'center',
              background: 'var(--role-accent-bg)',
              border: '1px solid var(--role-accent-border)',
              color: 'var(--role-accent)',
              fontFamily: 'var(--font-mono)',
              fontWeight: 700,
            }}
          >
            {initials}
          </div>
          <h3>{displayName}</h3>
          <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)', marginBottom: '1rem' }}>{profil.email}</p>

          <div style={{ display: 'grid', gap: '0.6rem', fontSize: '0.84rem', borderTop: '1px solid var(--border-hairline)', paddingTop: '0.9rem' }}>
            <div>
              <span className="stat-label">Rôle</span>
              <div>{enumLabel(profil.role)}</div>
            </div>

            {profil.role === 'ETUDIANT' && (
              <>
                <div><span className="stat-label">N° Étudiant</span><div className="mono">{profil.numeroEtudiant}</div></div>
                <div><span className="stat-label">Filière</span><div>{profil.filiereCode} — {profil.filiereLibelle}</div></div>
                <div><span className="stat-label">Année d'étude</span><div>{profil.anneeEtude}ème année</div></div>
                {profil.anneeLibelle && (
                  <div><span className="stat-label">Année universitaire</span><div className="mono">{profil.anneeLibelle}</div></div>
                )}
                <div>
                  <span className="stat-label">CV actuel</span>
                  <div style={{ color: profil.cvDisponible ? 'var(--success-text)' : 'var(--ink-muted)', marginTop: '0.15rem' }}>
                    {profil.cvDisponible ? 'Enregistré (PDF)' : 'Non déposé'}
                  </div>
                  {profil.cvDisponible && (
                    <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap', marginTop: '0.55rem' }}>
                      <button type="button" className="btn btn-outline btn-sm" onClick={() => setPreviewOpen(true)}>
                        <Eye size={14} />
                        Aperçu CV
                      </button>
                      <button type="button" className="btn btn-primary btn-sm" onClick={handleDownloadCv} disabled={downloadingCv}>
                        <Download size={14} />
                        {downloadingCv ? 'Téléchargement...' : 'Télécharger CV'}
                      </button>
                    </div>
                  )}
                </div>
              </>
            )}

            {profil.role === 'ENTREPRISE' && (
              <>
                <div><span className="stat-label">Raison sociale</span><div>{profil.raisonSociale}</div></div>
                <div><span className="stat-label">Nom enregistré</span><div>{profil.nom}</div></div>
                <div>
                  <span className="stat-label">Statut du compte</span>
                  <div style={{ marginTop: '0.2rem' }}>
                    <StatusBadge status={profil.validee ? 'VALIDEE' : 'EN_ATTENTE'} />
                  </div>
                </div>
              </>
            )}

            {profil.role === 'COORDINATEUR' && profil.filiereCode && (
              <div><span className="stat-label">Filière rattachée</span><div>{profil.filiereCode} — {profil.filiereLibelle}</div></div>
            )}
          </div>
        </aside>

        <form onSubmit={handleSave} className="surface-panel">
          <h3 style={{ marginBottom: '1rem' }}>{meta.section}</h3>

          {profil.role === 'ETUDIANT' && (
            <>
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Téléphone</label>
                  <input className="input" maxLength={30} value={telephone} onChange={(e) => setTelephone(e.target.value)} />
                </div>
                <div className="form-group">
                  <label className="form-label">Liens professionnels (LinkedIn, GitHub)</label>
                  <input className="input" maxLength={500} value={liens} onChange={(e) => setLiens(e.target.value)} />
                </div>
              </div>
              <div className="form-group">
                <label className="form-label">Compétences clés</label>
                <input className="input" maxLength={500} value={competences} onChange={(e) => setCompetences(e.target.value)} />
              </div>
              <div className="form-group">
                <label className="form-label">Mettre à jour le CV par défaut (PDF)</label>
                <input className="input" type="file" accept=".pdf" onChange={(e) => setCvFile(e.target.files?.[0] || null)} />
              </div>
            </>
          )}

          {profil.role === 'ENTREPRISE' && (
            <>
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Responsable RH / Contact</label>
                  <input className="input" maxLength={120} value={responsable} onChange={(e) => setResponsable(e.target.value)} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Téléphone</label>
                  <input className="input" maxLength={30} value={telephone} onChange={(e) => setTelephone(e.target.value)} />
                </div>
              </div>
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Secteur</label>
                  <input className="input" maxLength={100} value={secteur} onChange={(e) => setSecteur(e.target.value)} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Ville</label>
                  <input className="input" maxLength={80} value={ville} onChange={(e) => setVille(e.target.value)} required />
                </div>
              </div>
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Adresse</label>
                  <input className="input" maxLength={250} value={adresse} onChange={(e) => setAdresse(e.target.value)} />
                </div>
                <div className="form-group">
                  <label className="form-label">Site web</label>
                  <input className="input" maxLength={250} value={siteWeb} onChange={(e) => setSiteWeb(e.target.value)} />
                </div>
              </div>
            </>
          )}

          {profil.role === 'ENSEIGNANT' && (
            <>
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Téléphone</label>
                  <input className="input" maxLength={30} value={telephone} onChange={(e) => setTelephone(e.target.value)} />
                </div>
                <div className="form-group">
                  <label className="form-label">Département</label>
                  <input className="input" maxLength={120} value={departement} onChange={(e) => setDepartement(e.target.value)} />
                </div>
              </div>
              <div className="form-group">
                <label className="form-label">Spécialité</label>
                <input className="input" maxLength={150} value={specialite} onChange={(e) => setSpecialite(e.target.value)} />
              </div>
            </>
          )}

          {profil.role === 'COORDINATEUR' && (
            <div className="form-group" style={{ maxWidth: 360 }}>
              <label className="form-label">Téléphone</label>
              <input className="input" maxLength={30} value={telephone} onChange={(e) => setTelephone(e.target.value)} />
            </div>
          )}

          <button className="btn btn-primary" disabled={saving}>
            {saving ? 'Enregistrement...' : 'Enregistrer les modifications'}
          </button>
        </form>
      </div>

      {profil.role === 'ETUDIANT' && (
        <PdfPreviewModal
          open={previewOpen}
          title="Aperçu de mon CV"
          subtitle={`${profil.prenom || ''} ${profil.nom}`.trim()}
          previewUrl="/auth/profil/etudiant/cv/preview"
          downloadUrl="/auth/profil/etudiant/cv/download"
          downloadFilename={`CV_${safeNum}.pdf`}
          onClose={() => setPreviewOpen(false)}
        />
      )}
    </div>
  );
};
