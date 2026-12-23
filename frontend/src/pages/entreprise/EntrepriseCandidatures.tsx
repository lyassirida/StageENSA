import { enumLabel } from '../../utils/labels';
import React, { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../../api/client';
import { StatusBadge } from '../../components/StatusBadge';

export const EntrepriseCandidatures: React.FC = () => {
  const [cands, setCands] = useState<any[]>([]);
  const [detailsOpen, setDetailsOpen] = useState(false);
  const [loadingDetails, setLoadingDetails] = useState(false);
  const [details, setDetails] = useState<any>(null);
  const [detailsError, setDetailsError] = useState('');
  const [downloadingCv, setDownloadingCv] = useState(false);
  const [cvMsg, setCvMsg] = useState({ type: '', text: '' });
  const [entretienModal, setEntretienModal] = useState<any>(null);
  const [dateHeure, setDateHeure] = useState('');
  const [lieuOuLien, setLieuOuLien] = useState('');
  const [refusModal, setRefusModal] = useState<any>(null);
  const [motif, setMotif] = useState('');
  const [msg, setMsg] = useState({ type: '', text: '' });

  const load = () => api.get('/candidatures/entreprise').then((r) => setCands(r.data));
  useEffect(() => { load(); }, []);

  const openDetails = async (id: number) => {
    setDetailsOpen(true);
    setLoadingDetails(true);
    setDetails(null);
    setDetailsError('');
    setCvMsg({ type: '', text: '' });
    try {
      const res = await api.get(`/candidatures/${id}/details`);
      setDetails(res.data);
    } catch (err) {
      setDetailsError(getErrorMessage(err));
    } finally {
      setLoadingDetails(false);
    }
  };

  const downloadCv = async (id: number, numeroEtudiant?: string) => {
    setDownloadingCv(true);
    setCvMsg({ type: '', text: '' });
    try {
      const res = await api.get(`/candidatures/${id}/cv`, { responseType: 'blob' });
      const disposition: string = res.headers?.['content-disposition'] || '';
      const match = disposition.match(/filename="?([^";]+)"?/i);
      const filename = match?.[1] || `CV_${numeroEtudiant || id}.pdf`;
      const url = URL.createObjectURL(res.data);
      const link = document.createElement('a');
      link.href = url;
      link.download = filename;
      link.click();
      URL.revokeObjectURL(url);
      setCvMsg({ type: 'success', text: 'CV téléchargé avec succès.' });
    } catch (err: any) {
      let text = getErrorMessage(err);
      if (err?.response?.data instanceof Blob) {
        try {
          const parsed = JSON.parse(await err.response.data.text());
          if (parsed?.message) text = parsed.message;
        } catch {
          // keep fallback message
        }
      }
      setCvMsg({ type: 'error', text });
    } finally {
      setDownloadingCv(false);
    }
  };

  const action = async (url: string, body?: any) => {
    try {
      await api.post(url, body);
      setMsg({ type: 'success', text: 'Action effectuée.' });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  return (
    <div>
      <h2 style={{ marginBottom: '1rem' }}>Candidatures reçues</h2>
      {msg.text && <div className={`alert alert-${msg.type}`}>{msg.text}</div>}
      <div className="card table-wrap">
        <table>
          <thead>
            <tr>
              <th>Étudiant</th>
              <th>Filière</th>
              <th>Offre</th>
              <th>Statut</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {cands.map((c) => (
              <tr key={c.id}>
                <td><strong>{c.etudiant.prenom} {c.etudiant.nom}</strong><br /><small>{c.etudiant.email}</small></td>
                <td>{c.etudiant.filiere?.code}</td>
                <td>{c.offre.titre}</td>
                <td><StatusBadge status={c.statut} /></td>
                <td style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                  <button className="btn btn-outline btn-sm" onClick={() => openDetails(c.id)}>Détails</button>
                  {c.statut === 'SOUMISE' && (
                    <button className="btn btn-outline btn-sm" onClick={() => action(`/candidatures/${c.id}/examiner`)}>Examiner</button>
                  )}
                  {['SOUMISE', 'EN_EXAMEN'].includes(c.statut) && (
                    <button className="btn btn-primary btn-sm" onClick={() => setEntretienModal(c)}>Entretien</button>
                  )}
                  {['EN_EXAMEN', 'ENTRETIEN'].includes(c.statut) && (
                    <button className="btn btn-success btn-sm" onClick={() => action(`/candidatures/${c.id}/accepter`)}>Accepter</button>
                  )}
                  {['SOUMISE', 'EN_EXAMEN', 'ENTRETIEN'].includes(c.statut) && (
                    <button className="btn btn-danger btn-sm" onClick={() => setRefusModal(c)}>Refuser</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {detailsOpen && (
        <div className="modal-backdrop">
          <div className="modal-box" style={{ maxWidth: 680 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: '0.5rem', marginBottom: '0.9rem' }}>
              <div>
                <h3>Détails de la candidature</h3>
                {details && (
                  <div style={{ fontSize: '0.84rem', color: 'var(--text-muted)', marginTop: '0.2rem' }}>
                    {details.offre?.titre} · {enumLabel(details.offre?.type)} · {details.offre?.anneeUniversitaireLibelle}
                    {details.offre?.anneeCloturee && (
                      <span className="badge badge-gray" style={{ marginLeft: 6 }}>Année clôturée</span>
                    )}
                  </div>
                )}
              </div>
              <button className="btn btn-outline btn-sm" onClick={() => setDetailsOpen(false)}>Fermer</button>
            </div>

            {loadingDetails && <p style={{ color: 'var(--text-muted)' }}>Chargement des détails...</p>}
            {detailsError && <div className="alert alert-error">{detailsError}</div>}
            {cvMsg.text && <div className={`alert alert-${cvMsg.type}`}>{cvMsg.text}</div>}

            {details && (
              <div style={{ display: 'grid', gap: '0.9rem', fontSize: '0.88rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem', paddingBottom: '0.65rem', borderBottom: '1px solid var(--border)' }}>
                  <div>
                    <strong style={{ fontSize: '1rem' }}>{details.etudiant?.prenom} {details.etudiant?.nom}</strong>
                    <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                      {details.etudiant?.numeroEtudiant} · {details.etudiant?.filiereCode} — {details.etudiant?.filiereLibelle} ({details.etudiant?.anneeEtude}ème année)
                    </div>
                  </div>
                  <StatusBadge status={details.statut} />
                </div>

                <div className="grid grid-2" style={{ gap: '0.65rem' }}>
                  <div><strong>Email :</strong> {details.etudiant?.email || '-'}</div>
                  <div><strong>Téléphone :</strong> {details.etudiant?.telephone || '-'}</div>
                  <div><strong>Compétences :</strong> {details.etudiant?.competences || 'Non renseignées'}</div>
                  <div><strong>Liens pro :</strong> {details.etudiant?.liensProfessionnels || 'Non renseignés'}</div>
                  <div><strong>Date de candidature :</strong> {details.dateCandidature ? new Date(details.dateCandidature).toLocaleString('fr-FR') : '-'}</div>
                  <div><strong>Période offre :</strong> {details.offre?.dateDebut} → {details.offre?.dateFin}</div>
                </div>

                <div style={{ paddingTop: '0.5rem', borderTop: '1px solid var(--border)' }}>
                  <strong>Lettre de motivation :</strong>
                  <div style={{ marginTop: '0.25rem', whiteSpace: 'pre-wrap', color: 'var(--text-muted)' }}>
                    {details.lettreMotivation || 'Non renseignée.'}
                  </div>
                </div>

                <div>
                  <strong>Message complémentaire :</strong>
                  <div style={{ marginTop: '0.25rem', whiteSpace: 'pre-wrap', color: 'var(--text-muted)' }}>
                    {details.message || 'Aucun message.'}
                  </div>
                </div>

                {details.entretien && (
                  <div style={{ paddingTop: '0.5rem', borderTop: '1px solid var(--border)' }}>
                    <strong>Entretien planifié :</strong>{' '}
                    {details.entretien.dateHeure ? new Date(details.entretien.dateHeure).toLocaleString('fr-FR') : '-'} — {details.entretien.lieuOuLien}
                  </div>
                )}

                {details.motifRefus && (
                  <div className="alert alert-error" style={{ marginBottom: 0 }}>
                    <strong>Motif de refus :</strong> {details.motifRefus}
                  </div>
                )}

                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap', paddingTop: '0.75rem', borderTop: '1px solid var(--border)' }}>
                  {details.cvDisponible ? (
                    <button
                      className="btn btn-primary btn-sm"
                      disabled={downloadingCv}
                      onClick={() => downloadCv(details.id, details.etudiant?.numeroEtudiant)}
                    >
                      {downloadingCv ? 'Téléchargement...' : 'Télécharger le CV (PDF)'}
                    </button>
                  ) : (
                    <span style={{ color: 'var(--text-muted)', fontSize: '0.84rem' }}>
                      Aucun CV disponible pour cette candidature.
                    </span>
                  )}
                  <button className="btn btn-outline btn-sm" onClick={() => setDetailsOpen(false)}>Fermer</button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      {entretienModal && (
        <div className="modal-backdrop">
          <div className="modal-box">
            <h3>Planifier un entretien</h3>
            <div className="form-group" style={{ marginTop: '0.75rem' }}>
              <label className="form-label">Date et heure</label>
              <input className="input" type="datetime-local" value={dateHeure} onChange={(e) => setDateHeure(e.target.value)} />
            </div>
            <div className="form-group">
              <label className="form-label">Lieu ou lien visio</label>
              <input className="input" value={lieuOuLien} onChange={(e) => setLieuOuLien(e.target.value)} />
            </div>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
              <button className="btn btn-outline" onClick={() => setEntretienModal(null)}>Annuler</button>
              <button className="btn btn-primary" onClick={() => {
                action(`/candidatures/${entretienModal.id}/entretien`, { dateHeure, lieuOuLien, notes: '' });
                setEntretienModal(null);
              }}>Planifier</button>
            </div>
          </div>
        </div>
      )}

      {refusModal && (
        <div className="modal-backdrop">
          <div className="modal-box">
            <h3>Refuser la candidature (RG19)</h3>
            <div className="form-group" style={{ marginTop: '0.75rem' }}>
              <label className="form-label">Motif obligatoire</label>
              <textarea className="textarea" rows={3} value={motif} onChange={(e) => setMotif(e.target.value)} />
            </div>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
              <button className="btn btn-outline" onClick={() => setRefusModal(null)}>Annuler</button>
              <button className="btn btn-danger" onClick={() => {
                action(`/candidatures/${refusModal.id}/refuser`, { motif });
                setRefusModal(null);
                setMotif('');
              }}>Confirmer le refus</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
