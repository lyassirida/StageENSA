import React, { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../../api/client';
import { StatusBadge } from '../../components/StatusBadge';

export const MaConvention: React.FC = () => {
  const [convs, setConvs] = useState<any[]>([]);
  const [rapports, setRapports] = useState<any[]>([]);
  const [avenants, setAvenants] = useState<any[]>([]);
  const [soutenance, setSoutenance] = useState<any>(null);
  const [evaluation, setEvaluation] = useState<any>(null);
  const [titre, setTitre] = useState('');
  const [resume, setResume] = useState('');
  const [estFinal, setEstFinal] = useState(false);
  const [file, setFile] = useState<File | null>(null);
  const [signedFile, setSignedFile] = useState<File | null>(null);
  const [msg, setMsg] = useState({ type: '', text: '' });

  const load = async () => {
    const res = await api.get('/conventions/etudiant');
    setConvs(res.data);
    if (res.data.length > 0) {
      const convId = res.data[0].id;
      api.get(`/suivi/conventions/${convId}/rapports`).then((r) => setRapports(r.data));
      api.get(`/conventions/${convId}/avenants`).then((r) => setAvenants(r.data || [])).catch(() => setAvenants([]));
      api.get(`/soutenances/convention/${convId}`).then((r) => setSoutenance(r.data)).catch(() => setSoutenance(null));
      api.get(`/suivi/conventions/${convId}/evaluation`).then((r) => setEvaluation(r.data)).catch(() => setEvaluation(null));
    }
  };

  useEffect(() => { load(); }, []);

  const downloadBlob = async (url: string, fallbackName: string) => {
    try {
      const res = await api.get(url, { responseType: 'blob' });
      const blobUrl = URL.createObjectURL(res.data);
      const a = document.createElement('a');
      a.href = blobUrl;
      a.download = fallbackName;
      a.click();
      URL.revokeObjectURL(blobUrl);
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const downloadPdf = async (id: number, num: string) => {
    await downloadBlob(`/conventions/${id}/pdf`, `${num || 'convention'}.pdf`);
  };

  const downloadSignedPdf = async (id: number, num: string) => {
    await downloadBlob(`/conventions/${id}/pdf-signe`, `Convention_Signee_${num || id}.pdf`);
  };

  const downloadRapportPdf = async (rapportId: number) => {
    await downloadBlob(`/suivi/rapports/${rapportId}/pdf`, `Rapport_${rapportId}.pdf`);
  };

  const uploadSigned = async (id: number) => {
    if (!signedFile) return;
    try {
      const fd = new FormData();
      fd.append('file', signedFile);
      await api.post(`/conventions/${id}/signer`, fd);
      setMsg({ type: 'success', text: 'Convention signée déposée !' });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const uploadRapport = async (e: React.FormEvent, convId: number) => {
    e.preventDefault();
    if (!file) return;
    try {
      const fd = new FormData();
      fd.append('titre', titre);
      fd.append('resume', resume);
      fd.append('estFinal', String(estFinal));
      fd.append('file', file);
      await api.post(`/suivi/conventions/${convId}/rapports`, fd);
      setMsg({ type: 'success', text: estFinal ? 'Rapport final déposé !' : 'Rapport d’avancement déposé !' });
      setTitre('');
      setResume('');
      setFile(null);
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const conv = convs[0];
  const stepIndex = !conv ? 0 : conv.statut === 'BROUILLON' ? 1 : conv.statut === 'A_VALIDER' ? 2 : conv.statut === 'VALIDEE' ? 3 : 4;
  const typeStage = conv?.candidature?.offre?.type;
  const isPfe = typeStage === 'PFE';
  const juryNotesCount = (soutenance?.jury || []).filter((j: any) => j.note != null).length;

  return (
    <div>
      <div className="page-hero">
        <div>
          <div className="page-kicker">Document officiel &amp; Suivi pédagogique</div>
          <h2>Ma Convention de Stage</h2>
        </div>
        {conv && <StatusBadge status={conv.statut} />}
      </div>

      {msg.text && <div className={`alert alert-${msg.type}`}>{msg.text}</div>}

      {!conv ? (
        <div className="surface-panel">Aucune convention active. Confirmez d'abord une candidature acceptée.</div>
      ) : (
        <>
          <div className="stepper">
            {[
              { n: '01', t: 'Brouillon entreprise' },
              { n: '02', t: 'Validation coordinateur' },
              { n: '03', t: 'PDF généré & signature' },
              { n: '04', t: 'Stage actif & rapports' },
            ].map((s, idx) => (
              <div key={s.n} className={`step-item ${stepIndex > idx + 1 ? 'done' : stepIndex === idx + 1 ? 'current' : ''}`}>
                <div className="step-num">ÉTAPE {s.n}</div>
                <div className="step-title">{s.t}</div>
              </div>
            ))}
          </div>

          <div className="split-asymmetric">
            <div className="surface-panel">
              <div className="page-kicker">{conv.numeroUnique || 'En attente de numérotation'}</div>
              <h3 style={{ fontSize: '1.15rem', marginBottom: '0.75rem' }}>{conv.sujet}</h3>
              <div style={{ display: 'grid', gap: '0.5rem', fontSize: '0.88rem', color: 'var(--ink-secondary)', marginBottom: '1.25rem' }}>
                <div><strong>Entreprise :</strong> {conv.entreprise.raisonSociale}</div>
                <div><strong>Tuteur :</strong> {conv.tuteurEntreprise || 'À compléter par l’entreprise'}</div>
                <div><strong>Période :</strong> {conv.dateDebut} → {conv.dateFin}</div>
                <div><strong>Encadrant pédagogique :</strong> {conv.encadrant ? `${conv.encadrant.prenom} ${conv.encadrant.nom}` : 'En attente'}</div>
              </div>

              <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap', alignItems: 'center' }}>
                {conv.pdfDisponible && (
                  <button className="btn btn-primary btn-sm" onClick={() => downloadPdf(conv.id, conv.numeroUnique)}>Télécharger PDF Convention</button>
                )}
                {conv.signedPdfDisponible && (
                  <button className="btn btn-outline btn-sm" onClick={() => downloadSignedPdf(conv.id, conv.numeroUnique)}>Télécharger convention signée</button>
                )}
                {conv.statut === 'VALIDEE' && (
                  <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
                    <input type="file" accept=".pdf" onChange={(e) => setSignedFile(e.target.files?.[0] || null)} />
                    <button className="btn btn-success btn-sm" onClick={() => uploadSigned(conv.id)}>Déposer version signée</button>
                  </div>
                )}
              </div>

              {isPfe && soutenance && (
                <div style={{ marginTop: '1.5rem', paddingTop: '1.25rem', borderTop: '1px solid var(--border-hairline)' }}>
                  <div className="page-kicker">Soutenance PFE</div>
                  <p>Date : <strong>{soutenance.dateSoutenance}</strong> à <strong>{soutenance.heureDebut}</strong> — Salle <strong>{soutenance.salle.nom}</strong></p>
                  {soutenance.noteFinale != null ? (
                    <div style={{ marginTop: '0.6rem', display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
                      <span>Note finale : <strong>{soutenance.noteFinale} / 20</strong></span>
                      <span className={`badge ${soutenance.admis ? 'badge-green' : 'badge-red'}`}>
                        {soutenance.admis ? 'Admis' : 'Ajourné'}
                      </span>
                      {soutenance.mention && (
                        <span className={`badge ${soutenance.admis ? 'badge-blue' : 'badge-red'}`}>{soutenance.mention}</span>
                      )}
                    </div>
                  ) : juryNotesCount >= 3 ? (
                    <div style={{ marginTop: '0.6rem' }}>
                      <span className="badge badge-amber">
                        <span className="badge-dot" aria-hidden="true" />
                        En attente de l'évaluation du tuteur entreprise (RG41)
                      </span>
                    </div>
                  ) : (
                    <p style={{ marginTop: '0.5rem', fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
                      Notes du jury incomplètes ({juryNotesCount}/3)
                    </p>
                  )}
                  {evaluation && (
                    <p style={{ marginTop: '0.45rem', fontSize: '0.82rem', color: 'var(--ink-muted)' }}>
                      Évaluation tuteur entreprise enregistrée : <strong>{evaluation.noteGlobale} / 20</strong>
                    </p>
                  )}
                </div>
              )}

              {!isPfe && (
                <div style={{ marginTop: '1.5rem', paddingTop: '1.25rem', borderTop: '1px solid var(--border-hairline)' }}>
                  <div className="page-kicker">Résultat du stage ({typeStage === 'STAGE_INITIATION' ? "Stage d'initiation" : "Stage d'été"})</div>
                  {evaluation ? (
                    <div style={{ display: 'grid', gap: '0.5rem', marginTop: '0.4rem' }}>
                      <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
                        <span>Note finale : <strong>{evaluation.noteFinale ?? evaluation.noteGlobale} / 20</strong></span>
                        <span className={`badge ${evaluation.admis ? 'badge-green' : 'badge-red'}`}>
                          {evaluation.admis ? 'Admis' : 'Ajourné'}
                        </span>
                        {evaluation.mention && (
                          <span className={`badge ${evaluation.admis ? 'badge-blue' : 'badge-red'}`}>{evaluation.mention}</span>
                        )}
                      </div>
                      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(120px, 1fr))', gap: '0.4rem', fontSize: '0.82rem', color: 'var(--ink-secondary)' }}>
                        <div>Technique : <strong>{evaluation.noteTechnique}/20</strong></div>
                        <div>Autonomie : <strong>{evaluation.noteAutonomie}/20</strong></div>
                        <div>Communication : <strong>{evaluation.noteCommunication}/20</strong></div>
                        <div>Intégration : <strong>{evaluation.noteIntegration}/20</strong></div>
                      </div>
                      {evaluation.appreciation && (
                        <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>
                          Appréciation : {evaluation.appreciation}
                        </p>
                      )}
                    </div>
                  ) : (
                    <div style={{ marginTop: '0.4rem' }}>
                      <span className="badge badge-amber">
                        <span className="badge-dot" aria-hidden="true" />
                        En attente de l'évaluation du tuteur entreprise (RG41)
                      </span>
                    </div>
                  )}
                </div>
              )}

              {(conv.statut === 'SIGNEE' || avenants.length > 0) && (
                <div style={{ marginTop: '1.5rem', paddingTop: '1.25rem', borderTop: '1px solid var(--border-hairline)' }}>
                  <div className="page-kicker">Avenants (RG29)</div>
                  {avenants.length === 0 ? (
                    <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>Aucun avenant enregistré pour cette convention.</p>
                  ) : (
                    <div style={{ display: 'grid', gap: '0.5rem', marginTop: '0.4rem' }}>
                      {avenants.map((av) => (
                        <div key={av.id} style={{ background: 'var(--bg-inset)', border: '1px solid var(--border-hairline)', borderRadius: 6, padding: '0.6rem 0.75rem' }}>
                          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.2rem' }}>
                            <StatusBadge status={av.statut} />
                            <small style={{ color: 'var(--ink-muted)' }}>
                              {av.dateDemande ? new Date(av.dateDemande).toLocaleString('fr-FR') : '-'}
                              {av.dateValidation ? ` · Traité le ${new Date(av.dateValidation).toLocaleString('fr-FR')}` : ''}
                            </small>
                          </div>
                          <div style={{ fontSize: '0.85rem' }}>{av.objetModification}</div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              )}
            </div>

            <div>
              {conv.statut === 'SIGNEE' && (
                <div className="surface-panel" style={{ marginBottom: '1.25rem' }}>
                  <h3 style={{ marginBottom: '0.85rem' }}>Déposer un rapport</h3>
                  <form onSubmit={(e) => uploadRapport(e, conv.id)}>
                    <div className="form-group">
                      <label className="form-label">Titre</label>
                      <input className="input" value={titre} onChange={(e) => setTitre(e.target.value)} required />
                    </div>
                    <div className="form-group">
                      <label className="form-label">Résumé</label>
                      <textarea className="textarea" rows={2} value={resume} onChange={(e) => setResume(e.target.value)} />
                    </div>
                    <div className="form-group">
                      <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', fontSize: '0.84rem' }}>
                        <input type="checkbox" checked={estFinal} onChange={(e) => setEstFinal(e.target.checked)} />
                        Rapport final PFE (PDF &le; 20 Mo)
                      </label>
                    </div>
                    <div className="form-group">
                      <input className="input" type="file" accept=".pdf" onChange={(e) => setFile(e.target.files?.[0] || null)} required />
                    </div>
                    <button className="btn btn-primary btn-sm" style={{ width: '100%', justifyContent: 'center' }}>Envoyer le rapport</button>
                  </form>
                </div>
              )}

              <h3 style={{ marginBottom: '0.65rem' }}>Rapports &amp; Commentaires</h3>
              <div className="feed-list">
                {rapports.length === 0 && <div style={{ padding: '1rem 0', color: 'var(--ink-muted)' }}>Aucun rapport déposé.</div>}
                {rapports.map((r) => (
                  <div key={r.id} className="feed-row" style={{ flexDirection: 'column', alignItems: 'stretch' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.5rem', flexWrap: 'wrap' }}>
                      <strong>{r.titre} {r.estFinal && <span className="badge badge-blue">FINAL</span>}</strong>
                      <small style={{ color: 'var(--ink-muted)' }}>{r.dateDepot ? new Date(r.dateDepot).toLocaleString('fr-FR') : '-'}</small>
                    </div>
                    {r.resume && <p style={{ fontSize: '0.82rem', color: 'var(--ink-muted)', marginTop: '0.2rem' }}>{r.resume}</p>}
                    {r.fichierDisponible && (
                      <div style={{ marginTop: '0.35rem' }}>
                        <button type="button" className="btn btn-outline btn-sm" onClick={() => downloadRapportPdf(r.id)}>Télécharger PDF</button>
                      </div>
                    )}
                    {r.commentaires?.map((cm: any) => (
                      <div key={cm.id} style={{ background: 'var(--bg-inset)', padding: '0.45rem 0.65rem', borderRadius: 6, marginTop: '0.4rem', fontSize: '0.82rem', border: '1px solid var(--border-hairline)' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.15rem' }}>
                          <strong style={{ color: 'var(--cyan)' }}>
                            {cm.auteur?.role === 'ENTREPRISE'
                              ? `Tuteur entreprise · ${cm.auteur?.raisonSociale || cm.auteur?.nom}`
                              : `Encadrant pédagogique · ${cm.auteur?.prenom} ${cm.auteur?.nom}`}
                          </strong>
                          <small style={{ color: 'var(--ink-muted)' }}>{cm.dateCommentaire ? new Date(cm.dateCommentaire).toLocaleString('fr-FR') : ''}</small>
                        </div>
                        <div>{cm.contenu}</div>
                      </div>
                    ))}
                  </div>
                ))}
              </div>
            </div>
          </div>
        </>
      )}
    </div>
  );
};
