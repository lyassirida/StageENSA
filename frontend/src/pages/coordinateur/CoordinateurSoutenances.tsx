import React, { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../../api/client';
import { StatusBadge } from '../../components/StatusBadge';

export const CoordinateurSoutenances: React.FC = () => {
  const [soutenances, setSoutenances] = useState<any[]>([]);
  const [conventions, setConventions] = useState<any[]>([]);
  const [enseignants, setEnseignants] = useState<any[]>([]);
  const [salles, setSalles] = useState<any[]>([]);
  const [demandes, setDemandes] = useState<any[]>([]);
  const [form, setForm] = useState({ conventionId: '', salleId: '', dateSoutenance: '', heureDebut: '09:00', presidentId: '', examinateurId: '' });
  const [msg, setMsg] = useState({ type: '', text: '' });

  const load = () => {
    api.get('/soutenances').then((r) => setSoutenances(r.data));
    api.get('/conventions/coordinateur').then((r) => setConventions(r.data));
    api.get('/coordinateur/enseignants').then((r) => setEnseignants(r.data));
    api.get('/public/referentiels').then((r) => setSalles(r.data.salles));
    api.get('/soutenances/demandes-modification').then((r) => setDemandes(r.data));
  };
  useEffect(() => { load(); }, []);

  const planifier = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.post('/soutenances', {
        conventionId: Number(form.conventionId),
        salleId: Number(form.salleId),
        dateSoutenance: form.dateSoutenance,
        heureDebut: form.heureDebut,
        presidentId: Number(form.presidentId),
        examinateurId: Number(form.examinateurId),
      });
      setMsg({ type: 'success', text: 'Soutenance planifiée sans conflit (RG40) !' });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const validerPv = async (id: number) => {
    try {
      await api.post(`/soutenances/${id}/valider-pv`);
      setMsg({ type: 'success', text: 'PV validé et notes verrouillées (RG43).' });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const downloadPv = async (id: number) => {
    const res = await api.get(`/soutenances/${id}/pv-pdf`, { responseType: 'blob' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(res.data);
    a.download = `PV_Soutenance_${id}.pdf`;
    a.click();
  };

  const traiterDemande = async (demandeId: number, approuver: boolean) => {
    try {
      await api.post(`/soutenances/demandes-modification/${demandeId}/traiter`, null, {
        params: { approuver },
      });
      setMsg({
        type: 'success',
        text: approuver
          ? 'Demande approuvée : note mise à jour et procès-verbal recalculé (RG43).'
          : 'Demande de modification refusée (RG43).',
      });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  return (
    <div className="grid" style={{ gap: '1.25rem' }}>
      <h2>Planification des Soutenances & Procès-Verbaux</h2>
      {msg.text && <div className={`alert alert-${msg.type}`}>{msg.text}</div>}

      <div className="card">
        <h3 style={{ marginBottom: '0.75rem' }}>Programmer une soutenance PFE (RG37-RG40)</h3>
        <form onSubmit={planifier} className="grid grid-3 form-fields">
          <label className="field">Convention PFE
          <select className="select" value={form.conventionId} onChange={(e) => setForm({ ...form, conventionId: e.target.value })} required>
            <option value="">Sélectionner une convention</option>
            {conventions.map((c) => <option key={c.id} value={c.id}>{c.etudiant.prenom} {c.etudiant.nom} — {c.sujet}</option>)}
          </select>
          </label>
          <label className="field">Salle
          <select className="select" value={form.salleId} onChange={(e) => setForm({ ...form, salleId: e.target.value })} required>
            <option value="">Sélectionner une salle</option>
            {salles.map((s) => <option key={s.id} value={s.id}>{s.nom}</option>)}
          </select>
          </label>
          <label className="field">Date
          <input className="input" type="date" value={form.dateSoutenance} onChange={(e) => setForm({ ...form, dateSoutenance: e.target.value })} required />
          </label>
          <label className="field">Heure de début
          <input className="input" type="time" value={form.heureDebut} onChange={(e) => setForm({ ...form, heureDebut: e.target.value })} required />
          </label>
          <label className="field">Président du jury
          <select className="select" value={form.presidentId} onChange={(e) => setForm({ ...form, presidentId: e.target.value })} required>
            <option value="">Sélectionner un enseignant</option>
            {enseignants.map((e) => <option key={e.id} value={e.id}>{e.prenom} {e.nom}</option>)}
          </select>
          </label>
          <label className="field">Examinateur
          <select className="select" value={form.examinateurId} onChange={(e) => setForm({ ...form, examinateurId: e.target.value })} required>
            <option value="">Sélectionner un enseignant</option>
            {enseignants.map((e) => <option key={e.id} value={e.id}>{e.prenom} {e.nom}</option>)}
          </select>
          </label>
          <button className="btn btn-primary form-submit">Planifier la soutenance</button>
        </form>
      </div>

      <div className="card table-wrap">
        <table>
          <thead><tr><th>Étudiant</th><th>Date & Heure</th><th>Salle</th><th>Note Finale</th><th>Mention</th><th>Actions</th></tr></thead>
          <tbody>
            {soutenances.map((s) => {
              const juryNotesCount = (s.jury || []).filter((j: any) => j.note != null).length;
              const waitingTutor = s.noteFinale == null && juryNotesCount >= 3;
              return (
                <tr key={s.id}>
                  <td><strong>{s.convention.etudiant.prenom} {s.convention.etudiant.nom}</strong></td>
                  <td>{s.dateSoutenance} à {s.heureDebut}</td>
                  <td>{s.salle.nom}</td>
                  <td>
                    {s.noteFinale != null ? (
                      <strong>{s.noteFinale} / 20</strong>
                    ) : waitingTutor ? (
                      <span className="badge badge-amber">
                        <span className="badge-dot" aria-hidden="true" />
                        En attente éval. tuteur
                      </span>
                    ) : (
                      <span style={{ color: 'var(--ink-muted)', fontSize: '0.82rem' }}>
                        Notes incomplètes ({juryNotesCount}/3)
                      </span>
                    )}
                  </td>
                  <td>
                    {s.noteFinale != null && s.mention ? (
                      <span className={`badge ${s.admis ? 'badge-green' : 'badge-red'}`}>{s.mention}</span>
                    ) : waitingTutor ? (
                      <span style={{ color: 'var(--ink-muted)', fontSize: '0.82rem' }}>En attente</span>
                    ) : (
                      '-'
                    )}
                  </td>
                  <td style={{ display: 'flex', gap: '0.4rem', alignItems: 'center', flexWrap: 'wrap' }}>
                    {!s.pvValide ? (
                      <button className="btn btn-success btn-sm" onClick={() => validerPv(s.id)}>Valider PV</button>
                    ) : (
                      <StatusBadge status="PV_VERROUILLE" />
                    )}
                    <button className="btn btn-outline btn-sm" onClick={() => downloadPv(s.id)}>PDF PV</button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      <div className="card table-wrap">
        <h3 style={{ marginBottom: '0.75rem' }}>
          Demandes de modification de notes ({demandes.filter((d) => d.statut === 'EN_ATTENTE').length} en attente)
        </h3>
        {demandes.length === 0 ? (
          <p style={{ color: 'var(--text-muted)', fontSize: '0.88rem' }}>Aucune demande pour votre filière.</p>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Étudiant</th>
                <th>Demandeur</th>
                <th>Nouvelle note</th>
                <th>Motif</th>
                <th>Date</th>
                <th>Statut</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {demandes.map((d) => (
                <tr key={d.id}>
                  <td><strong>{d.soutenance?.convention?.etudiant?.prenom} {d.soutenance?.convention?.etudiant?.nom}</strong></td>
                  <td>{d.demandeur?.prenom} {d.demandeur?.nom}</td>
                  <td>{d.nouvelleNote} / 20</td>
                  <td>{d.motif}</td>
                  <td>{d.dateDemande ? new Date(d.dateDemande).toLocaleString('fr-FR') : '-'}</td>
                  <td><StatusBadge status={d.statut} /></td>
                  <td>
                    {d.statut === 'EN_ATTENTE' && (
                      <div style={{ display: 'flex', gap: '0.4rem' }}>
                        <button className="btn btn-success btn-sm" onClick={() => traiterDemande(d.id, true)}>Approuver</button>
                        <button className="btn btn-danger btn-sm" onClick={() => traiterDemande(d.id, false)}>Refuser</button>
                      </div>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
};
