import { enumLabel } from '../../utils/labels';
import React, { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../../api/client';

const EMPTY_FILTERS = { q: '', type: '', ville: '', entreprise: '', competence: '' };

export const OffresCatalogue: React.FC = () => {
  const [offres, setOffres] = useState<any[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [filters, setFilters] = useState(EMPTY_FILTERS);
  const [selectedOffre, setSelectedOffre] = useState<any>(null);
  const [lettre, setLettre] = useState('');
  const [message, setMessage] = useState('');
  const [cvFile, setCvFile] = useState<File | null>(null);
  const [feedback, setFeedback] = useState({ type: '', text: '' });

  const load = async (p = page, activeFilters = filters) => {
    const params: Record<string, string | number> = { page: p, size: 9 };
    Object.entries(activeFilters).forEach(([k, v]) => {
      const trimmed = v.trim();
      if (trimmed) params[k] = trimmed;
    });
    setLoading(true);
    setLoadError('');
    try {
      const r = await api.get('/offres/catalogue', { params });
      setOffres(r.data.content || []);
      setTotalPages(r.data.totalPages || 0);
    } catch (err) {
      setOffres([]);
      setTotalPages(0);
      setLoadError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(0, EMPTY_FILTERS); }, []);

  const handleApply = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback({ type: '', text: '' });
    try {
      const fd = new FormData();
      fd.append('offreId', String(selectedOffre.id));
      fd.append('lettreMotivation', lettre);
      fd.append('message', message);
      if (cvFile) fd.append('cv', cvFile);
      await api.post('/candidatures/postuler', fd);
      setFeedback({ type: 'success', text: 'Candidature envoyée avec succès !' });
      setSelectedOffre(null);
      setLettre('');
      setMessage('');
      setCvFile(null);
    } catch (err) {
      setFeedback({ type: 'error', text: getErrorMessage(err) });
    }
  };

  return (
    <div>
      <div className="page-hero">
        <div>
          <div className="page-kicker">Opportunités validées</div>
          <h2>Catalogue des offres</h2>
        </div>
        <span style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>{offres.length} offre(s) affichée(s)</span>
      </div>

      {feedback.text && <div className={`alert alert-${feedback.type}`}>{feedback.text}</div>}

      <div className="split-catalogue">
        <aside className="surface-panel surface-sticky">
          <h3 style={{ marginBottom: '0.9rem' }}>Filtres de recherche</h3>
          <div className="form-group">
            <label className="form-label">Mot-clé</label>
            <input className="input" placeholder="Titre, sujet..." value={filters.q} onChange={(e) => setFilters({ ...filters, q: e.target.value })} />
          </div>
          <div className="form-group">
            <label className="form-label">Type de stage</label>
            <select className="select" value={filters.type} onChange={(e) => setFilters({ ...filters, type: e.target.value })}>
              <option value="">Tous les types</option>
              <option value="PFE">PFE (4-6 mois)</option>
              <option value="STAGE_ETE">Stage d'été (2-3 mois)</option>
              <option value="STAGE_INITIATION">Stage initiation (1-2 mois)</option>
            </select>
          </div>
          <div className="form-group">
            <label className="form-label">Ville</label>
            <input className="input" placeholder="Casablanca, Rabat..." value={filters.ville} onChange={(e) => setFilters({ ...filters, ville: e.target.value })} />
          </div>
          <div className="form-group">
            <label className="form-label">Entreprise</label>
            <input className="input" placeholder="Nom de l'entreprise..." value={filters.entreprise} onChange={(e) => setFilters({ ...filters, entreprise: e.target.value })} />
          </div>
          <div className="form-group">
            <label className="form-label">Compétence</label>
            <input className="input" placeholder="Java, React, Python..." value={filters.competence} onChange={(e) => setFilters({ ...filters, competence: e.target.value })} />
          </div>
          <div style={{ display: 'flex', gap: '0.5rem', marginTop: '0.5rem' }}>
            <button className="btn btn-primary btn-sm" style={{ flex: 1, justifyContent: 'center' }} onClick={() => { setPage(0); load(0, filters); }} disabled={loading}>Filtrer</button>
            <button className="btn btn-outline btn-sm" onClick={() => { setFilters(EMPTY_FILTERS); setPage(0); load(0, EMPTY_FILTERS); }} disabled={loading}>Reset</button>
          </div>
        </aside>

        <div>
          {loadError && <div className="alert alert-error">{loadError}</div>}
          {loading ? (
            <div style={{ padding: '2rem 0', color: 'var(--ink-muted)' }}>Chargement des offres...</div>
          ) : (
            <div className="offer-grid">
              {!loadError && offres.length === 0 && (
                <div style={{ padding: '2rem 0', color: 'var(--ink-muted)' }}>Aucune offre ne correspond à ces critères.</div>
              )}
              {offres.map((o) => (
                <article key={o.id} className="offer-card">
                  <div className="offer-avatar" aria-hidden="true">{o.entreprise.raisonSociale.charAt(0)}</div>
                  <div style={{ flex: 1 }}>
                    <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', marginBottom: '0.35rem', flexWrap: 'wrap' }}>
                      <span className="badge badge-blue">{enumLabel(o.type)}</span>
                      <span className="mono" style={{ fontSize: '0.75rem', color: 'var(--ink-muted)' }}>{o.dureeMois} mois · {o.lieu}</span>
                      <span className="mono" style={{ fontSize: '0.75rem', color: 'var(--ink-muted)' }}>· Limite {o.dateLimite}</span>
                    </div>
                    <h3 style={{ fontSize: '1.08rem', marginBottom: '0.25rem' }}>{o.titre}</h3>
                    <div style={{ fontSize: '0.84rem', color: 'var(--cyan)', fontWeight: 600, marginBottom: '0.45rem' }}>
                      {o.entreprise.raisonSociale}
                    </div>
                    <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)', maxWidth: '70ch', marginBottom: '0.45rem' }}>
                      {o.description.slice(0, 150)}...
                    </p>
                    <div style={{ fontSize: '0.76rem', color: 'var(--ink-secondary)' }}>
                      Compétences : <code>{o.competencesDemandees}</code>
                    </div>
                  </div>
                  <button className="btn btn-primary btn-sm" onClick={() => setSelectedOffre(o)}>Postuler</button>
                </article>
              ))}
            </div>
          )}

          {!loading && totalPages > 1 && (
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem', marginTop: '1.25rem' }}>
              <button className="btn btn-outline btn-sm" disabled={page === 0} onClick={() => { setPage(page - 1); load(page - 1, filters); }}>Précédent</button>
              <span style={{ alignSelf: 'center', fontSize: '0.84rem', color: 'var(--ink-muted)' }}>Page {page + 1} / {totalPages}</span>
              <button className="btn btn-outline btn-sm" disabled={page + 1 >= totalPages} onClick={() => { setPage(page + 1); load(page + 1, filters); }}>Suivant</button>
            </div>
          )}
        </div>
      </div>

      {selectedOffre && (
        <div className="modal-backdrop">
          <div className="modal-box">
            <h3>Postuler à : {selectedOffre.titre}</h3>
            <p style={{ fontSize: '0.85rem', color: 'var(--ink-muted)', marginBottom: '1rem' }}>{selectedOffre.entreprise.raisonSociale}</p>
            <form onSubmit={handleApply}>
              <div className="form-group">
                <label className="form-label">CV (PDF, optionnel si déjà dans profil)</label>
                <input className="input" type="file" accept=".pdf" onChange={(e) => setCvFile(e.target.files?.[0] || null)} />
              </div>
              <div className="form-group">
                <label className="form-label">Lettre de motivation</label>
                <textarea className="textarea" rows={4} value={lettre} onChange={(e) => setLettre(e.target.value)} required />
              </div>
              <div className="form-group">
                <label className="form-label">Message complémentaire</label>
                <input className="input" value={message} onChange={(e) => setMessage(e.target.value)} />
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setSelectedOffre(null)}>Annuler</button>
                <button type="submit" className="btn btn-primary">Envoyer ma candidature</button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
