import { enumLabel } from '../../utils/labels';
import React, { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../../api/client';
import { StatusBadge } from '../../components/StatusBadge';

export const MesCandidatures: React.FC = () => {
  const [items, setItems] = useState<any[]>([]);
  const [tab, setTab] = useState<'ALL' | 'ACTIVES' | 'ACCEPTEE' | 'CLOSED'>('ALL');
  const [msg, setMsg] = useState({ type: '', text: '' });

  const load = () => api.get('/candidatures/etudiant').then((r) => setItems(r.data));
  useEffect(() => { load(); }, []);

  const retirer = async (id: number) => {
    try {
      await api.post(`/candidatures/${id}/retirer`);
      setMsg({ type: 'success', text: 'Candidature retirée.' });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const confirmer = async (id: number) => {
    try {
      await api.post(`/candidatures/${id}/confirmer`);
      setMsg({ type: 'success', text: 'Offre confirmée ! Votre convention a été créée automatiquement (RG24).' });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const filtered = items.filter((c) => {
    if (tab === 'ACTIVES') return ['SOUMISE', 'EN_EXAMEN', 'ENTRETIEN'].includes(c.statut);
    if (tab === 'ACCEPTEE') return c.statut === 'ACCEPTEE';
    if (tab === 'CLOSED') return ['CONFIRMEE', 'REFUSEE', 'RETIREE', 'ANNULEE'].includes(c.statut);
    return true;
  });

  return (
    <div>
      <div className="page-hero">
        <div>
          <div className="page-kicker">Suivi en temps réel · Max 5 actives</div>
          <h2>Mes candidatures</h2>
        </div>
      </div>

      {msg.text && <div className={`alert alert-${msg.type}`}>{msg.text}</div>}

      <div className="tab-bar">
        <button className={`tab-btn ${tab === 'ALL' ? 'active' : ''}`} onClick={() => setTab('ALL')}>Toutes ({items.length})</button>
        <button className={`tab-btn ${tab === 'ACTIVES' ? 'active' : ''}`} onClick={() => setTab('ACTIVES')}>En cours</button>
        <button className={`tab-btn ${tab === 'ACCEPTEE' ? 'active' : ''}`} onClick={() => setTab('ACCEPTEE')}>Acceptées</button>
        <button className={`tab-btn ${tab === 'CLOSED' ? 'active' : ''}`} onClick={() => setTab('CLOSED')}>Clôturées</button>
      </div>

      <div className="feed-list">
        {filtered.length === 0 && (
          <div style={{ padding: '2rem 0', color: 'var(--ink-muted)' }}>Aucune candidature dans cette catégorie.</div>
        )}
        {filtered.map((c) => (
          <div key={c.id} className="feed-row">
            <div style={{ flex: 1 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', flexWrap: 'wrap' }}>
                <strong style={{ fontSize: '1rem' }}>{c.offre.titre}</strong>
                <StatusBadge status={c.statut} />
              </div>
              <div style={{ fontSize: '0.82rem', color: 'var(--ink-muted)', marginTop: '0.2rem' }}>
                {c.offre.entreprise.raisonSociale} · {enumLabel(c.offre.type)}
              </div>
              {c.entretien && (
                <div style={{ fontSize: '0.82rem', color: 'var(--cyan)', marginTop: '0.35rem' }}>
                  Entretien prévu le {new Date(c.entretien.dateHeure).toLocaleString('fr-FR')} — {c.entretien.lieuOuLien}
                </div>
              )}
              {c.motifRefus && (
                <div style={{ fontSize: '0.82rem', color: 'var(--danger-text)', marginTop: '0.35rem' }}>
                  Motif : {c.motifRefus}
                </div>
              )}
            </div>

            <div style={{ display: 'flex', gap: '0.5rem' }}>
              {['SOUMISE', 'EN_EXAMEN', 'ENTRETIEN'].includes(c.statut) && (
                <button className="btn btn-outline btn-sm" onClick={() => retirer(c.id)}>Retirer</button>
              )}
              {c.statut === 'ACCEPTEE' && (
                <button className="btn btn-primary btn-sm" onClick={() => confirmer(c.id)}>Confirmer ce stage</button>
              )}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
