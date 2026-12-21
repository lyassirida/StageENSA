import React, { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../../api/client';
import { StatusBadge } from '../../components/StatusBadge';

export const EntrepriseConventions: React.FC = () => {
  const [convs, setConvs] = useState<any[]>([]);
  const [evalByConv, setEvalByConv] = useState<Record<number, any>>({});
  const [editConv, setEditConv] = useState<any>(null);
  const [evalConv, setEvalConv] = useState<any>(null);
  const [selectedConv, setSelectedConv] = useState<any>(null);
  const [avenantConv, setAvenantConv] = useState<any>(null);
  const [avenants, setAvenants] = useState<any[]>([]);
  const [avenantObjet, setAvenantObjet] = useState('');
  const [avenantLoading, setAvenantLoading] = useState(false);
  const [avenantSubmitting, setAvenantSubmitting] = useState(false);
  const [rapports, setRapports] = useState<any[]>([]);
  const [loadingRapports, setLoadingRapports] = useState(false);
  const [commentByRapport, setCommentByRapport] = useState<Record<number, string>>({});
  const [submittingRapportId, setSubmittingRapportId] = useState<number | null>(null);
  const [msg, setMsg] = useState({ type: '', text: '' });
  const [form, setForm] = useState({
    tuteurEntreprise: '', tuteurEmail: '', tuteurTelephone: '',
    sujet: '', missions: '', gratificationPrevue: false, montantGratification: ''
  });
  const [evalForm, setEvalForm] = useState({
    noteTechnique: 15, noteAutonomie: 15, noteCommunication: 15, noteIntegration: 15, appreciation: ''
  });

  const load = () => api.get('/conventions/entreprise').then((r) => {
    const list = r.data || [];
    setConvs(list);
    list
      .filter((c: any) => c.statut === 'SIGNEE')
      .forEach((c: any) => {
        api.get(`/suivi/conventions/${c.id}/evaluation`)
          .then((er) => {
            if (er.data) {
              setEvalByConv((prev) => ({ ...prev, [c.id]: er.data }));
            }
          })
          .catch(() => {});
      });
  });
  useEffect(() => { load(); }, []);

  const openComplete = (c: any) => {
    setEditConv(c);
    setForm({
      tuteurEntreprise: c.tuteurEntreprise || '',
      tuteurEmail: c.tuteurEmail || '',
      tuteurTelephone: c.tuteurTelephone || '',
      sujet: c.sujet || '',
      missions: c.missions || '',
      gratificationPrevue: c.gratificationPrevue || false,
      montantGratification: c.montantGratification ? String(c.montantGratification) : ''
    });
  };

  const submitComplete = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.put(`/conventions/${editConv.id}/completer`, {
        ...form,
        montantGratification: form.gratificationPrevue ? Number(form.montantGratification) : null
      });
      setMsg({ type: 'success', text: 'Convention complétée et transmise au coordinateur.' });
      setEditConv(null);
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const submitEval = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.post(`/suivi/conventions/${evalConv.id}/evaluation`, evalForm);
      setMsg({ type: 'success', text: 'Évaluation enregistrée.' });
      setEvalConv(null);
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const openAvenants = async (conv: any) => {
    setAvenantConv(conv);
    setAvenantObjet('');
    setAvenantLoading(true);
    try {
      const res = await api.get(`/conventions/${conv.id}/avenants`);
      setAvenants(res.data || []);
    } catch (err) {
      setAvenants([]);
      setMsg({ type: 'error', text: getErrorMessage(err) });
    } finally {
      setAvenantLoading(false);
    }
  };

  const submitAvenant = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!avenantConv) return;
    const objet = avenantObjet.trim();
    if (!objet) {
      setMsg({ type: 'error', text: "L'objet de la modification est obligatoire (RG29)." });
      return;
    }
    setAvenantSubmitting(true);
    try {
      await api.post(`/conventions/${avenantConv.id}/avenants`, { objetModification: objet });
      setAvenantObjet('');
      setMsg({ type: 'success', text: "Demande d'avenant transmise au coordinateur de filière (RG29)." });
      const res = await api.get(`/conventions/${avenantConv.id}/avenants`);
      setAvenants(res.data || []);
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    } finally {
      setAvenantSubmitting(false);
    }
  };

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
      setMsg({ type: 'success', text: 'Commentaire horodaté enregistré au nom du tuteur entreprise (F5.3, RG35).' });
      await openRapports(selectedConv);
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    } finally {
      setSubmittingRapportId(null);
    }
  };

  const downloadBlob = async (url: string, filename: string) => {
    try {
      const res = await api.get(url, { responseType: 'blob' });
      const blobUrl = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = blobUrl;
      a.download = filename;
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

  return (
    <div>
      <h2 style={{ marginBottom: '1rem' }}>Conventions & Évaluation des Stagiaires</h2>
      {msg.text && <div className={`alert alert-${msg.type}`}>{msg.text}</div>}

      <div className="card table-wrap">
        <table>
          <thead>
            <tr>
              <th>Étudiant</th>
              <th>Sujet</th>
              <th>Période</th>
              <th>Statut</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {convs.map((c) => (
              <tr key={c.id}>
                <td><strong>{c.etudiant.prenom} {c.etudiant.nom}</strong></td>
                <td>{c.sujet}</td>
                <td>{c.dateDebut} → {c.dateFin}</td>
                <td><StatusBadge status={c.statut} /></td>
                <td style={{ display: 'flex', gap: '0.4rem' }}>
                  {['BROUILLON', 'REFUSEE', 'A_VALIDER'].includes(c.statut) && (
                    <button className="btn btn-primary btn-sm" onClick={() => openComplete(c)}>Compléter</button>
                  )}
                  {c.statut === 'SIGNEE' && (
                    <>
                      <button className="btn btn-outline btn-sm" onClick={() => openRapports(c)}>Rapports</button>
                      <button className="btn btn-outline btn-sm" onClick={() => openAvenants(c)}>Avenant</button>
                      {c.signedPdfDisponible && (
                        <button className="btn btn-outline btn-sm" onClick={() => downloadBlob(`/conventions/${c.id}/pdf-signe`, `Convention_Signee_${c.numeroUnique || c.id}.pdf`)}>PDF signé</button>
                      )}
                      {evalByConv[c.id] ? (
                        <span className="badge badge-green">
                          <span className="badge-dot" aria-hidden="true" />
                          Évalué : {evalByConv[c.id].noteGlobale}/20
                          {evalByConv[c.id].mention ? ` (${evalByConv[c.id].mention})` : ''}
                        </span>
                      ) : (
                        <button className="btn btn-success btn-sm" onClick={() => setEvalConv(c)}>Évaluer (F5.4)</button>
                      )}
                    </>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {selectedConv && (
        <div className="card" style={{ marginTop: '1.25rem' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem', flexWrap: 'wrap', gap: '0.5rem' }}>
            <div>
              <h3>Rapports de {selectedConv.etudiant.prenom} {selectedConv.etudiant.nom}</h3>
              <div style={{ fontSize: '0.82rem', color: 'var(--text-muted)' }}>
                Commentaires publiés par le compte entreprise au nom du tuteur
                {selectedConv.tuteurEntreprise ? ` (${selectedConv.tuteurEntreprise})` : ''} — horodatés et non supprimables (RG35).
              </div>
            </div>
            <button className="btn btn-outline btn-sm" onClick={() => setSelectedConv(null)}>Fermer</button>
          </div>
          {loadingRapports && <p style={{ color: 'var(--text-muted)' }}>Chargement des rapports...</p>}
          {!loadingRapports && rapports.length === 0 && <p style={{ color: 'var(--text-muted)' }}>Aucun rapport déposé pour ce stage.</p>}
          {!loadingRapports && rapports.map((r) => (
            <div key={r.id} style={{ padding: '0.85rem 0', borderBottom: '1px solid var(--border)' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.5rem', flexWrap: 'wrap' }}>
                <strong>{r.titre} {r.estFinal && <span className="badge badge-blue">FINAL</span>}</strong>
                <small style={{ color: 'var(--text-muted)' }}>{r.dateDepot ? new Date(r.dateDepot).toLocaleString('fr-FR') : '-'}</small>
              </div>
              {r.resume && <p style={{ fontSize: '0.84rem', color: 'var(--text-muted)', marginTop: '0.25rem' }}>{r.resume}</p>}
              {r.fichierDisponible && (
                <div style={{ marginTop: '0.35rem' }}>
                  <button type="button" className="btn btn-outline btn-sm" onClick={() => downloadBlob(`/suivi/rapports/${r.id}/pdf`, `Rapport_${r.id}.pdf`)}>Télécharger PDF</button>
                </div>
              )}
              {r.commentaires?.length > 0 && (
                <div style={{ display: 'grid', gap: '0.35rem', marginTop: '0.5rem' }}>
                  {r.commentaires.map((cm: any) => (
                    <div key={cm.id} style={{ background: 'var(--bg-inset)', padding: '0.5rem 0.65rem', borderRadius: 6, fontSize: '0.84rem', border: '1px solid var(--border)' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.15rem' }}>
                        <strong style={{ color: 'var(--cyan)' }}>{formatAuthor(cm.auteur)}</strong>
                        <small style={{ color: 'var(--text-muted)' }}>{cm.dateCommentaire ? new Date(cm.dateCommentaire).toLocaleString('fr-FR') : ''}</small>
                      </div>
                      <div>{cm.contenu}</div>
                    </div>
                  ))}
                </div>
              )}
              <div style={{ display: 'flex', gap: '0.5rem', marginTop: '0.6rem' }}>
                <input
                  className="input"
                  placeholder="Ajouter un commentaire du tuteur entreprise (RG35)..."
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

      {avenantConv && (
        <div className="modal-backdrop">
          <div className="modal-box modal-lg">
            <div className="modal-header">
              <div>
                <h3 className="modal-title">Avenants — {avenantConv.numeroUnique || `Convention #${avenantConv.id}`}</h3>
                <div className="modal-subtitle">
                  {avenantConv.etudiant.prenom} {avenantConv.etudiant.nom} — Une convention signée n'est modifiable que par avenant validé (RG29).
                </div>
              </div>
              <button type="button" className="btn btn-outline btn-sm" onClick={() => setAvenantConv(null)}>Fermer</button>
            </div>

            <form onSubmit={submitAvenant} style={{ marginBottom: '1.15rem' }}>
              <div className="form-group">
                <label className="form-label">Objet de la modification demandée</label>
                <textarea
                  className="textarea"
                  rows={3}
                  placeholder="Décrivez précisément la modification souhaitée..."
                  value={avenantObjet}
                  onChange={(e) => setAvenantObjet(e.target.value)}
                  required
                />
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end' }}>
                <button type="submit" className="btn btn-primary btn-sm" disabled={avenantSubmitting || !avenantObjet.trim()}>
                  {avenantSubmitting ? 'Envoi...' : "Soumettre la demande d'avenant"}
                </button>
              </div>
            </form>

            <div style={{ borderTop: '1px solid var(--border-subtle)', paddingTop: '0.9rem' }}>
              <h4 style={{ fontSize: '0.88rem', marginBottom: '0.6rem' }}>Historique des avenants</h4>
              {avenantLoading && <p style={{ color: 'var(--ink-muted)', fontSize: '0.84rem' }}>Chargement...</p>}
              {!avenantLoading && avenants.length === 0 && (
                <p style={{ color: 'var(--ink-muted)', fontSize: '0.84rem' }}>Aucun avenant enregistré pour cette convention.</p>
              )}
              {!avenantLoading && avenants.length > 0 && (
                <div style={{ display: 'grid', gap: '0.5rem' }}>
                  {avenants.map((av) => (
                    <div key={av.id} style={{ background: 'var(--bg-inset)', border: '1px solid var(--border-hairline)', borderRadius: 6, padding: '0.65rem 0.8rem' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.25rem' }}>
                        <StatusBadge status={av.statut} />
                        <small style={{ color: 'var(--ink-muted)' }}>
                          Demandé le {av.dateDemande ? new Date(av.dateDemande).toLocaleString('fr-FR') : '-'}
                          {av.dateValidation ? ` · Traité le ${new Date(av.dateValidation).toLocaleString('fr-FR')}` : ''}
                        </small>
                      </div>
                      <div style={{ fontSize: '0.86rem' }}>{av.objetModification}</div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {editConv && (
        <div className="modal-backdrop">
          <div className="modal-box">
            <h3>Compléter la convention (RG25)</h3>
            <form onSubmit={submitComplete}>
              <div className="form-group">
                <label className="form-label">Tuteur en entreprise</label>
                <input className="input" value={form.tuteurEntreprise} onChange={(e) => setForm({ ...form, tuteurEntreprise: e.target.value })} required />
              </div>
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Email tuteur</label>
                  <input className="input" type="email" value={form.tuteurEmail} onChange={(e) => setForm({ ...form, tuteurEmail: e.target.value })} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Téléphone</label>
                  <input className="input" value={form.tuteurTelephone} onChange={(e) => setForm({ ...form, tuteurTelephone: e.target.value })} />
                </div>
              </div>
              <div className="form-group">
                <label className="form-label">Sujet</label>
                <input className="input" value={form.sujet} onChange={(e) => setForm({ ...form, sujet: e.target.value })} required />
              </div>
              <div className="form-group">
                <label className="form-label">Missions</label>
                <textarea className="textarea" rows={3} value={form.missions} onChange={(e) => setForm({ ...form, missions: e.target.value })} required />
              </div>
              <div className="form-group">
                <label style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                  <input type="checkbox" checked={form.gratificationPrevue} onChange={(e) => setForm({ ...form, gratificationPrevue: e.target.checked })} />
                  Gratification prévue
                </label>
              </div>
              {form.gratificationPrevue && (
                <div className="form-group">
                  <label className="form-label">Montant mensuel (MAD &gt; 0)</label>
                  <input className="input" type="number" min={1} value={form.montantGratification} onChange={(e) => setForm({ ...form, montantGratification: e.target.value })} required />
                </div>
              )}
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setEditConv(null)}>Annuler</button>
                <button type="submit" className="btn btn-primary">Valider & Envoyer</button>
              </div>
            </form>
          </div>
        </div>
      )}

      {evalConv && (
        <div className="modal-backdrop">
          <div className="modal-box">
            <h3>Évaluation de fin de stage (0 à 20)</h3>
            <form onSubmit={submitEval}>
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Technique (/20)</label>
                  <input className="input" type="number" min={0} max={20} step={0.5} value={evalForm.noteTechnique} onChange={(e) => setEvalForm({ ...evalForm, noteTechnique: Number(e.target.value) })} />
                </div>
                <div className="form-group">
                  <label className="form-label">Autonomie (/20)</label>
                  <input className="input" type="number" min={0} max={20} step={0.5} value={evalForm.noteAutonomie} onChange={(e) => setEvalForm({ ...evalForm, noteAutonomie: Number(e.target.value) })} />
                </div>
                <div className="form-group">
                  <label className="form-label">Communication (/20)</label>
                  <input className="input" type="number" min={0} max={20} step={0.5} value={evalForm.noteCommunication} onChange={(e) => setEvalForm({ ...evalForm, noteCommunication: Number(e.target.value) })} />
                </div>
                <div className="form-group">
                  <label className="form-label">Intégration (/20)</label>
                  <input className="input" type="number" min={0} max={20} step={0.5} value={evalForm.noteIntegration} onChange={(e) => setEvalForm({ ...evalForm, noteIntegration: Number(e.target.value) })} />
                </div>
              </div>
              <div className="form-group">
                <label className="form-label">Appréciation générale</label>
                <textarea className="textarea" rows={3} value={evalForm.appreciation} onChange={(e) => setEvalForm({ ...evalForm, appreciation: e.target.value })} />
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setEvalConv(null)}>Annuler</button>
                <button type="submit" className="btn btn-success">Enregistrer</button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
