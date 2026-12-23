import { enumLabel } from '../../utils/labels';
import React, { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../../api/client';
import { StatusBadge } from '../../components/StatusBadge';

export const CoordinateurGestion: React.FC = () => {
  const [entreprises, setEntreprises] = useState<any[]>([]);
  const [etudiants, setEtudiants] = useState<any[]>([]);
  const [refusEtudiant, setRefusEtudiant] = useState<any>(null);
  const [refusEtudiantMotif, setRefusEtudiantMotif] = useState('');
  const [offres, setOffres] = useState<any[]>([]);
  const [conventions, setConventions] = useState<any[]>([]);
  const [avenants, setAvenants] = useState<any[]>([]);
  const [refusAvenant, setRefusAvenant] = useState<any>(null);
  const [refusAvenantMotif, setRefusAvenantMotif] = useState('');
  const [enseignants, setEnseignants] = useState<any[]>([]);
  const [ensForm, setEnsForm] = useState({ email: '', password: '', nom: '', prenom: '', departement: '', specialite: '' });
  const [msg, setMsg] = useState({ type: '', text: '' });

  const load = () => {
    api.get('/coordinateur/entreprises').then((r) => setEntreprises(r.data));
    api.get('/coordinateur/etudiants').then((r) => setEtudiants(r.data));
    api.get('/offres/en-attente').then((r) => setOffres(r.data));
    api.get('/conventions/coordinateur').then((r) => setConventions(r.data));
    api.get('/conventions/avenants').then((r) => setAvenants(r.data));
    api.get('/coordinateur/enseignants').then((r) => setEnseignants(r.data));
  };
  useEffect(() => { load(); }, []);

  const validerEnt = async (id: number, approuver: boolean) => {
    const motif = approuver ? '' : (prompt('Motif de refus :') || 'Non conforme');
    try {
      await api.post(`/coordinateur/entreprises/${id}/validation`, { approuver, motif });
      load();
    } catch (err) { setMsg({ type: 'error', text: getErrorMessage(err) }); }
  };

  const validerEtu = async (id: number, approuver: boolean, motif = '') => {
    try {
      await api.post(`/coordinateur/etudiants/${id}/validation`, { approuver, motif });
      setMsg({ type: 'success', text: approuver ? 'Compte étudiant validé.' : 'Compte étudiant refusé avec motif (RG45).' });
      setRefusEtudiant(null);
      setRefusEtudiantMotif('');
      load();
    } catch (err) { setMsg({ type: 'error', text: getErrorMessage(err) }); }
  };

  const validerOffre = async (id: number, approuver: boolean) => {
    const motif = approuver ? '' : (prompt('Motif de refus obligatoire (RG9) :') || '');
    try {
      await api.post(`/offres/${id}/validation`, { approuver, motif });
      load();
    } catch (err) { setMsg({ type: 'error', text: getErrorMessage(err) }); }
  };

  const validerConv = async (id: number, approuver: boolean) => {
    const motif = approuver ? '' : (prompt('Motif de refus :') || '');
    try {
      await api.post(`/conventions/${id}/validation`, { approuver, motif });
      setMsg({ type: 'success', text: approuver ? 'Convention validée et PDF généré (RG30).' : 'Convention refusée.' });
      load();
    } catch (err) { setMsg({ type: 'error', text: getErrorMessage(err) }); }
  };

  const validerAvenant = async (id: number, approuver: boolean, motif = '') => {
    try {
      await api.post(`/conventions/avenants/${id}/validation`, { approuver, motif });
      setMsg({ type: 'success', text: approuver ? 'Avenant validé et enregistré (RG29).' : 'Avenant refusé avec motif (RG29, RG45).' });
      setRefusAvenant(null);
      setRefusAvenantMotif('');
      load();
    } catch (err) { setMsg({ type: 'error', text: getErrorMessage(err) }); }
  };

  const affecterEncadrant = async (convId: number, ensId: string) => {
    if (!ensId) return;
    try {
      await api.post(`/conventions/${convId}/encadrant/${ensId}`);
      setMsg({ type: 'success', text: 'Encadrant affecté.' });
      load();
    } catch (err) { setMsg({ type: 'error', text: getErrorMessage(err) }); }
  };

  const createEns = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.post('/coordinateur/enseignants', ensForm);
      setMsg({ type: 'success', text: 'Compte enseignant créé (F1.3).' });
      setEnsForm({ email: '', password: '', nom: '', prenom: '', departement: '', specialite: '' });
      load();
    } catch (err) { setMsg({ type: 'error', text: getErrorMessage(err) }); }
  };

  return (
    <div className="grid" style={{ gap: '1.25rem' }}>
      <div className="page-hero" style={{ marginBottom: 0 }}>
        <div>
          <div className="page-kicker">Workflows d'approbation</div>
          <h2>Validations &amp; Affectations</h2>
        </div>
      </div>
      {msg.text && <div className={`alert alert-${msg.type}`}>{msg.text}</div>}

      <div className="card">
        <h3 style={{ marginBottom: '0.75rem' }}>
          Comptes Étudiants ({etudiants.filter((e) => e.statutValidation === 'EN_ATTENTE').length} en attente)
        </h3>
        {etudiants.length === 0 ? (
          <p style={{ color: 'var(--ink-muted)', fontSize: '0.88rem' }}>Aucun étudiant enregistré pour votre filière.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Étudiant</th>
                  <th>N° Étudiant / Année</th>
                  <th>Email</th>
                  <th>Statut</th>
                  <th>Motif de refus</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {etudiants.map((e) => (
                  <tr key={e.id}>
                    <td><strong>{e.prenom} {e.nom}</strong></td>
                    <td>{e.numeroEtudiant} — {e.anneeEtude}e année</td>
                    <td>{e.email}</td>
                    <td><StatusBadge status={e.statutValidation || (e.validee ? 'VALIDEE' : 'EN_ATTENTE')} /></td>
                    <td>{e.motifRefus || '-'}</td>
                    <td style={{ display: 'flex', gap: '0.4rem' }}>
                      {!e.validee && (
                        <button className="btn btn-success btn-sm" onClick={() => validerEtu(e.id, true)}>Valider</button>
                      )}
                      {e.statutValidation !== 'REFUSEE' && (
                        <button className="btn btn-danger btn-sm" onClick={() => { setRefusEtudiant(e); setRefusEtudiantMotif(''); }}>Refuser</button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {refusEtudiant && (
        <div className="modal-backdrop">
          <div className="modal-box modal-sm">
            <h3 style={{ marginBottom: '0.4rem' }}>Refuser le compte étudiant</h3>
            <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)', marginBottom: '0.85rem' }}>
              <strong>{refusEtudiant.prenom} {refusEtudiant.nom}</strong> ({refusEtudiant.numeroEtudiant})
            </p>
            <form onSubmit={(e) => { e.preventDefault(); validerEtu(refusEtudiant.id, false, refusEtudiantMotif); }}>
              <div className="form-group">
                <label className="form-label">Motif de refus obligatoire (RG45)</label>
                <textarea
                  className="textarea"
                  rows={3}
                  value={refusEtudiantMotif}
                  onChange={(e) => setRefusEtudiantMotif(e.target.value)}
                  required
                />
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                <button type="button" className="btn btn-outline btn-sm" onClick={() => setRefusEtudiant(null)}>Annuler</button>
                <button type="submit" className="btn btn-danger btn-sm" disabled={!refusEtudiantMotif.trim()}>Confirmer le refus</button>
              </div>
            </form>
          </div>
        </div>
      )}

      <div className="card">
        <h3 style={{ marginBottom: '0.75rem' }}>Comptes Entreprises ({entreprises.filter((e) => !e.validee).length} en attente)</h3>
        <div className="table-wrap">
          <table>
            <thead><tr><th>Raison sociale</th><th>Secteur / Ville</th><th>Responsable</th><th>Statut</th><th>Actions</th></tr></thead>
            <tbody>
              {entreprises.map((e) => (
                <tr key={e.id}>
                  <td><strong>{e.raisonSociale}</strong></td>
                  <td>{e.secteur} — {e.ville}</td>
                  <td>{e.responsable}</td>
                  <td><StatusBadge status={e.validee ? 'VALIDEE' : 'EN_ATTENTE'} /></td>
                  <td style={{ display: 'flex', gap: '0.4rem' }}>
                    {!e.validee && <button className="btn btn-success btn-sm" onClick={() => validerEnt(e.id, true)}>Valider</button>}
                    <button className="btn btn-danger btn-sm" onClick={() => validerEnt(e.id, false)}>Refuser</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <h3 style={{ marginBottom: '0.75rem' }}>Offres en attente de validation ({offres.length})</h3>
        <div className="table-wrap">
          <table>
            <thead><tr><th>Titre</th><th>Entreprise</th><th>Type</th><th>Durée</th><th>Actions</th></tr></thead>
            <tbody>
              {offres.map((o) => (
                <tr key={o.id}>
                  <td><strong>{o.titre}</strong></td>
                  <td>{o.entreprise.raisonSociale}</td>
                  <td>{enumLabel(o.type)}</td>
                  <td>{o.dureeMois} mois</td>
                  <td style={{ display: 'flex', gap: '0.4rem' }}>
                    <button className="btn btn-success btn-sm" onClick={() => validerOffre(o.id, true)}>Publier</button>
                    <button className="btn btn-danger btn-sm" onClick={() => validerOffre(o.id, false)}>Refuser</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <h3 style={{ marginBottom: '0.75rem' }}>Conventions & Affectation des Encadrants</h3>
        <div className="table-wrap">
          <table>
            <thead><tr><th>Étudiant</th><th>Entreprise</th><th>Sujet</th><th>Statut</th><th>Encadrant (RG32)</th><th>Validation</th></tr></thead>
            <tbody>
              {conventions.map((c) => (
                <tr key={c.id}>
                  <td><strong>{c.etudiant.prenom} {c.etudiant.nom}</strong></td>
                  <td>{c.entreprise.raisonSociale}</td>
                  <td>{c.sujet}</td>
                  <td><StatusBadge status={c.statut} /></td>
                  <td>
                    <select className="select" value={c.encadrant?.id || ''} onChange={(e) => affecterEncadrant(c.id, e.target.value)}>
                      <option value="">Choisir un encadrant</option>
                      {enseignants.map((ens) => <option key={ens.id} value={ens.id}>{ens.prenom} {ens.nom}</option>)}
                    </select>
                  </td>
                  <td>
                    {c.statut === 'A_VALIDER' && (
                      <div style={{ display: 'flex', gap: '0.4rem' }}>
                        <button className="btn btn-success btn-sm" onClick={() => validerConv(c.id, true)}>Valider</button>
                        <button className="btn btn-danger btn-sm" onClick={() => validerConv(c.id, false)}>Refuser</button>
                      </div>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <h3 style={{ marginBottom: '0.75rem' }}>
          Avenants de conventions (RG29) ({avenants.filter((a) => a.statut === 'EN_ATTENTE').length} en attente)
        </h3>
        {avenants.length === 0 ? (
          <p style={{ color: 'var(--ink-muted)', fontSize: '0.88rem' }}>Aucun avenant soumis pour votre filière.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Convention</th>
                  <th>Étudiant</th>
                  <th>Entreprise</th>
                  <th>Objet de la modification</th>
                  <th>Demandé le</th>
                  <th>Statut</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {avenants.map((a) => (
                  <tr key={a.id}>
                    <td className="mono">{a.numeroConvention || `#${a.conventionId}`}</td>
                    <td><strong>{a.etudiantNom}</strong></td>
                    <td>{a.entrepriseNom}</td>
                    <td>{a.objetModification}</td>
                    <td>{a.dateDemande ? new Date(a.dateDemande).toLocaleString('fr-FR') : '-'}</td>
                    <td><StatusBadge status={a.statut} /></td>
                    <td>
                      {a.statut === 'EN_ATTENTE' && (
                        <div style={{ display: 'flex', gap: '0.4rem' }}>
                          <button className="btn btn-success btn-sm" onClick={() => validerAvenant(a.id, true)}>Valider</button>
                          <button className="btn btn-danger btn-sm" onClick={() => { setRefusAvenant(a); setRefusAvenantMotif(''); }}>Refuser</button>
                        </div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {refusAvenant && (
        <div className="modal-backdrop">
          <div className="modal-box modal-sm">
            <h3 style={{ marginBottom: '0.4rem' }}>Refuser l'avenant (RG29)</h3>
            <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)', marginBottom: '0.85rem' }}>
              Convention <strong>{refusAvenant.numeroConvention || `#${refusAvenant.conventionId}`}</strong> — {refusAvenant.etudiantNom}
            </p>
            <form onSubmit={(e) => { e.preventDefault(); validerAvenant(refusAvenant.id, false, refusAvenantMotif); }}>
              <div className="form-group">
                <label className="form-label">Motif de refus obligatoire (RG45)</label>
                <textarea
                  className="textarea"
                  rows={3}
                  value={refusAvenantMotif}
                  onChange={(e) => setRefusAvenantMotif(e.target.value)}
                  required
                />
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                <button type="button" className="btn btn-outline btn-sm" onClick={() => setRefusAvenant(null)}>Annuler</button>
                <button type="submit" className="btn btn-danger btn-sm" disabled={!refusAvenantMotif.trim()}>Confirmer le refus</button>
              </div>
            </form>
          </div>
        </div>
      )}

      <div className="card">
        <h3 style={{ marginBottom: '0.75rem' }}>Créer un compte Enseignant (F1.3)</h3>
        <form onSubmit={createEns} className="grid grid-3">
          <input className="input" placeholder="Prénom" value={ensForm.prenom} onChange={(e) => setEnsForm({ ...ensForm, prenom: e.target.value })} required />
          <input className="input" placeholder="Nom" value={ensForm.nom} onChange={(e) => setEnsForm({ ...ensForm, nom: e.target.value })} required />
          <input className="input" type="email" placeholder="Email" value={ensForm.email} onChange={(e) => setEnsForm({ ...ensForm, email: e.target.value })} required />
          <input className="input" type="password" placeholder="Mot de passe" value={ensForm.password} onChange={(e) => setEnsForm({ ...ensForm, password: e.target.value })} required />
          <input className="input" placeholder="Département" value={ensForm.departement} onChange={(e) => setEnsForm({ ...ensForm, departement: e.target.value })} />
          <button className="btn btn-primary">Créer Enseignant</button>
        </form>
      </div>
    </div>
  );
};
