import React, { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../../api/client';
import { StatusBadge } from '../../components/StatusBadge';

export const EnseignantDashboard: React.FC = () => {
  const [encadrements, setEncadrements] = useState<any[]>([]);
  const [jurys, setJurys] = useState<any[]>([]);
  const [demandes, setDemandes] = useState<any[]>([]);
  const [selectedConv, setSelectedConv] = useState<any>(null);
  const [rapports, setRapports] = useState<any[]>([]);
  const [loadingRapports, setLoadingRapports] = useState(false);
  const [commentByRapport, setCommentByRapport] = useState<Record<number, string>>({});
  const [submittingRapportId, setSubmittingRapportId] = useState<number | null>(null);
  const [noteInput, setNoteInput] = useState<Record<number, string>>({});
  const [modifModal, setModifModal] = useState<any>(null);
  const [modifNote, setModifNote] = useState('');
  const [modifMotif, setModifMotif] = useState('');
  const [msg, setMsg] = useState({ type: '', text: '' });

  const load = () => {
    api.get('/conventions/enseignant').then((r) => setEncadrements(r.data));
    api.get('/soutenances/enseignant').then((r) => setJurys(r.data));
    api.get('/soutenances/mes-demandes-modification').then((r) => setDemandes(r.data));
  };
  useEffect(() => { load(); }, []);

  const openRapports = async (conv: any) => {
    setSelectedConv(conv);
    setLoadingRapports(true);
    try {
      const res = await api.get(`/suivi/conventions/${conv.id}/rapports`);
      setRapports(res.data);
    } catch (err) {
      setRapports([]);
      setMsg({ type: 'error', text: getErrorMessage(err) });
    } finally {
      setLoadingRapports(false);
    }
  };

  const addComment = async (rapportId: number) => {
    const contenu = (commentByRapport[rapportId] || '').trim();
    if (!contenu) {
      setMsg({ type: 'error', text: 'Le commentaire ne peut pas être vide.' });
      return;
    }
    setSubmittingRapportId(rapportId);
    try {
      await api.post(`/suivi/rapports/${rapportId}/commentaires`, { contenu });
      setCommentByRapport((prev) => ({ ...prev, [rapportId]: '' }));
      setMsg({ type: 'success', text: 'Commentaire horodaté enregistré (RG35).' });
      await openRapports(selectedConv);
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    } finally {
      setSubmittingRapportId(null);
    }
  };

  const downloadRapportPdf = async (rapportId: number) => {
    try {
      const res = await api.get(`/suivi/rapports/${rapportId}/pdf`, { responseType: 'blob' });
      const blobUrl = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = blobUrl;
      a.download = `Rapport_${rapportId}.pdf`;
      a.click();
      URL.revokeObjectURL(blobUrl);
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const formatAuthor = (auteur: any) => {
    if (!auteur) return 'Auteur inconnu';
    if (auteur.role === 'ENTREPRISE') {
      return `Tuteur entreprise · ${auteur.raisonSociale || auteur.nom}`;
    }
    return `Encadrant pédagogique · ${auteur.prenom} ${auteur.nom}`;
  };

  const saveNote = async (soutenanceId: number) => {
    try {
      await api.post(`/soutenances/${soutenanceId}/note`, { note: Number(noteInput[soutenanceId]) });
      setMsg({ type: 'success', text: 'Note enregistrée.' });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const submitDemandeModif = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!modifModal) return;
    try {
      await api.post(`/soutenances/${modifModal.id}/demande-modification`, {
        nouvelleNote: Number(modifNote),
        motif: modifMotif,
      });
      setMsg({ type: 'success', text: 'Demande de modification envoyée au coordinateur (RG43).' });
      setModifModal(null);
      setModifNote('');
      setModifMotif('');
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  return (
    <div>
      <div className="page-hero">
        <div>
          <div className="page-kicker">Suivi Pédagogique &amp; Jurys</div>
          <h2>Espace Enseignant</h2>
        </div>
      </div>
      {msg.text && <div className={`alert alert-${msg.type}`}>{msg.text}</div>}

      <div className="grid grid-2">
        <div className="card">
          <h3 style={{ marginBottom: '0.75rem' }}>Étudiants encadrés ({encadrements.length} / 8)</h3>
          {encadrements.map((c) => (
            <div key={c.id} style={{ padding: '0.6rem 0', borderBottom: '1px solid var(--border)', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <div>
                <strong>{c.etudiant.prenom} {c.etudiant.nom}</strong> ({c.etudiant.filiere?.code})
                <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>{c.sujet}</div>
              </div>
              <button className="btn btn-outline btn-sm" onClick={() => openRapports(c)}>Rapports</button>
            </div>
          ))}
        </div>

        <div className="card">
          <h3 style={{ marginBottom: '0.75rem' }}>Mes Jurys de Soutenance</h3>
          {jurys.map((s) => {
            const juryNotesCount = (s.jury || []).filter((j: any) => j.note != null).length;
            const waitingTutor = s.noteFinale == null && juryNotesCount >= 3;
            return (
              <div key={s.id} style={{ padding: '0.7rem 0', borderBottom: '1px solid var(--border)' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                  <strong>{s.convention.etudiant.prenom} {s.convention.etudiant.nom}</strong>
                  <span className="badge badge-blue">{s.dateSoutenance} {s.heureDebut}</span>
                </div>
                <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)', margin: '0.25rem 0', display: 'flex', gap: '0.4rem', alignItems: 'center', flexWrap: 'wrap' }}>
                  <span>Salle : {s.salle.nom} — Note finale :</span>
                  {s.noteFinale != null ? (
                    <strong style={{ color: 'var(--ink-primary)' }}>{s.noteFinale} / 20 {s.mention ? `(${s.mention})` : ''}</strong>
                  ) : waitingTutor ? (
                    <span className="badge badge-amber">
                      <span className="badge-dot" aria-hidden="true" />
                      En attente éval. tuteur
                    </span>
                  ) : (
                    <span>Notes incomplètes ({juryNotesCount}/3)</span>
                  )}
                </div>
                {!s.notesVerrouillees ? (
                  <div style={{ display: 'flex', gap: '0.4rem', marginTop: '0.4rem' }}>
                    <input className="input" style={{ width: 110 }} type="number" min={0} max={20} step={0.5} placeholder="Note /20"
                      value={noteInput[s.id] || ''} onChange={(e) => setNoteInput({ ...noteInput, [s.id]: e.target.value })} />
                    <button className="btn btn-primary btn-sm" onClick={() => saveNote(s.id)}>Saisir</button>
                  </div>
                ) : (
                  <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', marginTop: '0.4rem', flexWrap: 'wrap' }}>
                    <StatusBadge status="PV_VERROUILLE" />
                    <button
                      className="btn btn-outline btn-sm"
                      onClick={() => { setModifModal(s); setModifNote(''); setModifMotif(''); }}
                    >
                      Demander modification
                    </button>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>

      <div className="card table-wrap" style={{ marginTop: '1.25rem' }}>
        <h3 style={{ marginBottom: '0.75rem' }}>Mes demandes de modification de notes (RG43)</h3>
        {demandes.length === 0 ? (
          <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>Aucune demande soumise.</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Étudiant</th>
                <th>Soutenance</th>
                <th>Nouvelle note</th>
                <th>Motif</th>
                <th>Date</th>
                <th>Statut</th>
              </tr>
            </thead>
            <tbody>
              {demandes.map((d) => (
                <tr key={d.id}>
                  <td><strong>{d.soutenance?.convention?.etudiant?.prenom} {d.soutenance?.convention?.etudiant?.nom}</strong></td>
                  <td>{d.soutenance?.dateSoutenance}</td>
                  <td>{d.nouvelleNote} / 20</td>
                  <td>{d.motif}</td>
                  <td>{d.dateDemande ? new Date(d.dateDemande).toLocaleString('fr-FR') : '-'}</td>
                  <td><StatusBadge status={d.statut} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>

      {modifModal && (
        <div className="modal-backdrop">
          <div className="modal-box">
            <h3>Demander une modification de note (RG43)</h3>
            <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)', marginTop: '0.25rem', marginBottom: '0.75rem' }}>
              Soutenance de <strong>{modifModal.convention?.etudiant?.prenom} {modifModal.convention?.etudiant?.nom}</strong>
            </p>
            <form onSubmit={submitDemandeModif}>
              <div className="form-group">
                <label className="form-label">Nouvelle note (/20)</label>
                <input
                  className="input"
                  type="number"
                  min={0}
                  max={20}
                  step={0.25}
                  value={modifNote}
                  onChange={(e) => setModifNote(e.target.value)}
                  required
                />
              </div>
              <div className="form-group">
                <label className="form-label">Motif obligatoire</label>
                <textarea
                  className="textarea"
                  rows={3}
                  value={modifMotif}
                  onChange={(e) => setModifMotif(e.target.value)}
                  required
                />
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setModifModal(null)}>Annuler</button>
                <button type="submit" className="btn btn-primary">Envoyer la demande</button>
              </div>
            </form>
          </div>
        </div>
      )}

      {selectedConv && (
        <div className="card" style={{ marginTop: '1.25rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.75rem' }}>
            <h3>Rapports de {selectedConv.etudiant.prenom} {selectedConv.etudiant.nom}</h3>
            <button className="btn btn-outline btn-sm" onClick={() => setSelectedConv(null)}>Fermer</button>
          </div>
          {loadingRapports && <p style={{ color: 'var(--text-muted)' }}>Chargement des rapports...</p>}
          {!loadingRapports && rapports.length === 0 && <p>Aucun rapport déposé.</p>}
          {!loadingRapports && rapports.map((r) => (
            <div key={r.id} style={{ padding: '0.75rem 0', borderBottom: '1px solid var(--border)' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.5rem', flexWrap: 'wrap' }}>
                <strong>{r.titre} {r.estFinal && <span className="badge badge-blue">FINAL</span>}</strong>
                <small style={{ color: 'var(--text-muted)' }}>{r.dateDepot ? new Date(r.dateDepot).toLocaleString('fr-FR') : '-'}</small>
              </div>
              {r.resume && <p style={{ fontSize: '0.84rem', color: 'var(--text-muted)', marginTop: '0.25rem' }}>{r.resume}</p>}
              {r.fichierDisponible && (
                <div style={{ marginTop: '0.35rem' }}>
                  <button type="button" className="btn btn-outline btn-sm" onClick={() => downloadRapportPdf(r.id)}>Télécharger PDF</button>
                </div>
              )}
              {r.commentaires?.map((cm: any) => (
                <div key={cm.id} style={{ background: 'var(--bg-inset)', padding: '0.5rem 0.65rem', marginTop: '0.35rem', borderRadius: 6, fontSize: '0.84rem', border: '1px solid var(--border)' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.15rem' }}>
                    <strong style={{ color: 'var(--cyan)' }}>{formatAuthor(cm.auteur)}</strong>
                    <small style={{ color: 'var(--text-muted)' }}>{cm.dateCommentaire ? new Date(cm.dateCommentaire).toLocaleString('fr-FR') : ''}</small>
                  </div>
                  <div>{cm.contenu}</div>
                </div>
              ))}
              <div style={{ display: 'flex', gap: '0.5rem', marginTop: '0.5rem' }}>
                <input
                  className="input"
                  placeholder="Ajouter un commentaire horodaté (RG35)..."
                  value={commentByRapport[r.id] || ''}
                  onChange={(e) => setCommentByRapport((prev) => ({ ...prev, [r.id]: e.target.value }))}
                />
                <button
                  className="btn btn-primary btn-sm"
                  disabled={submittingRapportId === r.id || !(commentByRapport[r.id] || '').trim()}
                  onClick={() => addComment(r.id)}
                >
                  {submittingRapportId === r.id ? 'Envoi...' : 'Commenter'}
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
