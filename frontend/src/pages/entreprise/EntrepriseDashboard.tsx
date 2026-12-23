import { enumLabel } from '../../utils/labels';
import React, { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../../api/client';
import { StatusBadge } from '../../components/StatusBadge';
import { useAuth } from '../../context/AuthContext';

const INITIAL_FORM = {
  titre: '', description: '', descriptionComplementaire: '', type: 'PFE', dureeMois: 5,
  dateDebut: '', dateFin: '', lieu: 'Casablanca', competencesDemandees: '',
  nombrePlaces: 1, dateLimite: '', filiereIds: [] as number[], soumettre: true,
};

export const EntrepriseDashboard: React.FC = () => {
  const { user } = useAuth();
  const [offres, setOffres] = useState<any[]>([]);
  const [filieres, setFilieres] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [showModal, setShowModal] = useState(false);
  const [editingOffre, setEditingOffre] = useState<any>(null);
  const [saving, setSaving] = useState(false);
  const [modalError, setModalError] = useState('');
  const [msg, setMsg] = useState({ type: '', text: '' });
  const [form, setForm] = useState({ ...INITIAL_FORM });

  const load = () => {
    setLoading(true);
    Promise.all([
      api.get('/offres/entreprise').then((r) => setOffres(r.data)),
      api.get('/public/referentiels').then((r) => setFilieres(r.data.filieres)),
    ])
      .catch((err) => setMsg({ type: 'error', text: getErrorMessage(err) }))
      .finally(() => setLoading(false));
  };
  useEffect(() => { load(); }, []);

  const isPublishedEdit = editingOffre?.statut === 'PUBLIEE';
  const isRefusedEdit = editingOffre?.statut === 'REFUSEE';

  const openCreateModal = () => {
    setEditingOffre(null);
    setForm({ ...INITIAL_FORM });
    setModalError('');
    setShowModal(true);
  };

  const openEditModal = (o: any) => {
    setEditingOffre(o);
    setForm({
      titre: o.titre || '',
      description: o.description || '',
      descriptionComplementaire: o.descriptionComplementaire || '',
      type: o.type || 'PFE',
      dureeMois: o.dureeMois ?? 5,
      dateDebut: o.dateDebut || '',
      dateFin: o.dateFin || '',
      lieu: o.lieu || '',
      competencesDemandees: o.competencesDemandees || '',
      nombrePlaces: o.nombrePlaces ?? 1,
      dateLimite: o.dateLimite || '',
      filiereIds: (o.filieresConcernees || []).map((f: any) => f.id),
      soumettre: false,
    });
    setModalError('');
    setShowModal(true);
  };

  const closeModal = () => {
    setShowModal(false);
    setEditingOffre(null);
    setModalError('');
  };

  const toggleFiliere = (id: number) => {
    if (isPublishedEdit) return;
    setForm((f) => ({
      ...f,
      filiereIds: f.filiereIds.includes(id) ? f.filiereIds.filter((x) => x !== id) : [...f.filiereIds, id],
    }));
  };

  const saveOffre = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setModalError('');
    try {
      if (editingOffre) {
        if (isPublishedEdit) {
          await api.put(`/offres/${editingOffre.id}`, {
            descriptionComplementaire: form.descriptionComplementaire,
            dateLimite: form.dateLimite,
          });
          setMsg({ type: 'success', text: 'Offre publiée mise à jour (description complémentaire / date limite, RG12).' });
        } else {
          await api.put(`/offres/${editingOffre.id}`, {
            titre: form.titre,
            description: form.description,
            descriptionComplementaire: form.descriptionComplementaire,
            type: form.type,
            dureeMois: form.dureeMois,
            dateDebut: form.dateDebut,
            dateFin: form.dateFin,
            lieu: form.lieu,
            competencesDemandees: form.competencesDemandees,
            nombrePlaces: form.nombrePlaces,
            dateLimite: form.dateLimite,
            filiereIds: form.filiereIds,
          });
          setMsg({
            type: 'success',
            text: isRefusedEdit
              ? 'Offre corrigée et remise en brouillon (RG9). Vous pouvez maintenant la soumettre.'
              : 'Brouillon mis à jour.',
          });
        }
      } else {
        await api.post('/offres', form);
        setMsg({ type: 'success', text: form.soumettre ? 'Offre soumise pour validation.' : 'Brouillon enregistré.' });
      }
      closeModal();
      load();
    } catch (err) {
      setModalError(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const soumettre = async (id: number) => {
    try {
      await api.post(`/offres/${id}/soumettre`);
      setMsg({ type: 'success', text: 'Offre soumise pour validation.' });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  const supprimer = async (id: number) => {
    try {
      await api.delete(`/offres/${id}`);
      setMsg({ type: 'success', text: 'Offre supprimée ou clôturée (RG14).' });
      load();
    } catch (err) {
      setMsg({ type: 'error', text: getErrorMessage(err) });
    }
  };

  return (
    <div>
      <div className="page-hero">
        <div>
          <div className="page-kicker">Portail Recruteur · {user?.raisonSociale}</div>
          <h2>Mes Offres de Stage</h2>
        </div>
        <button className="btn btn-primary" disabled={user?.validee === false} onClick={openCreateModal}>
          + Nouvelle offre
        </button>
      </div>

      {user?.validee === false && (
        <div className="alert alert-warning">
          Votre compte entreprise est en attente de validation par le coordinateur (RG3). Vous ne pouvez pas encore publier d'offres.
        </div>
      )}
      {msg.text && <div className={`alert alert-${msg.type}`}>{msg.text}</div>}

      <div className="card table-wrap">
        {loading ? (
          <p style={{ color: 'var(--text-muted)', padding: '0.75rem' }}>Chargement des offres...</p>
        ) : (
        <table>
          <thead>
            <tr>
              <th>Titre</th>
              <th>Type</th>
              <th>Durée</th>
              <th>Places</th>
              <th>Date limite</th>
              <th>Statut</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {offres.length === 0 && (
              <tr>
                <td colSpan={7} style={{ color: 'var(--text-muted)', textAlign: 'center', padding: '1.25rem' }}>
                  Aucune offre enregistrée.
                </td>
              </tr>
            )}
            {offres.map((o) => (
              <tr key={o.id}>
                <td>
                  <strong>{o.titre}</strong>
                  {o.motifRefus && <div style={{ color: 'var(--danger)', fontSize: '0.8rem' }}>Motif : {o.motifRefus}</div>}
                </td>
                <td>{enumLabel(o.type)}</td>
                <td>{o.dureeMois} mois</td>
                <td>{o.nombrePlaces}</td>
                <td>{o.dateLimite}</td>
                <td><StatusBadge status={o.statut} /></td>
                <td style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap', alignItems: 'center' }}>
                  {o.statut === 'BROUILLON' && (
                    <>
                      <button className="btn btn-outline btn-sm" onClick={() => openEditModal(o)}>Modifier</button>
                      <button className="btn btn-success btn-sm" onClick={() => soumettre(o.id)}>Soumettre</button>
                    </>
                  )}
                  {o.statut === 'REFUSEE' && (
                    <button className="btn btn-outline btn-sm" onClick={() => openEditModal(o)}>Corriger (RG9)</button>
                  )}
                  {o.statut === 'PUBLIEE' && (
                    <button className="btn btn-outline btn-sm" onClick={() => openEditModal(o)}>Modifier (RG12)</button>
                  )}
                  {o.statut === 'EN_ATTENTE' && (
                    <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>En validation</span>
                  )}
                  {o.statut !== 'CLOTUREE' && (
                    <button className="btn btn-danger btn-sm" onClick={() => supprimer(o.id)}>Supprimer / Clôturer</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        )}
      </div>

      {showModal && (
        <div className="modal-backdrop">
          <div className="modal-box">
            <h3 style={{ marginBottom: '0.75rem' }}>
              {editingOffre
                ? isPublishedEdit
                  ? "Modifier l'offre publiée (RG12)"
                  : isRefusedEdit
                    ? "Corriger l'offre refusée (RG9)"
                    : 'Modifier le brouillon'
                : 'Créer une offre'}
            </h3>
            {isPublishedEdit && (
              <div className="alert alert-warning" style={{ fontSize: '0.84rem' }}>
                Offre publiée : seuls la <strong>description complémentaire</strong> et la <strong>date limite</strong> peuvent être modifiés (RG12).
              </div>
            )}
            {isRefusedEdit && editingOffre.motifRefus && (
              <div className="alert alert-error" style={{ fontSize: '0.84rem' }}>
                <strong>Motif du refus :</strong> {editingOffre.motifRefus}. Enregistrer la correction remet l'offre en <strong>BROUILLON</strong> (RG9).
              </div>
            )}
            {modalError && <div className="alert alert-error" style={{ fontSize: '0.84rem' }}>{modalError}</div>}
            <form onSubmit={saveOffre}>
              <div className="form-group">
                <label className="form-label">Titre</label>
                <input className="input" value={form.titre} disabled={isPublishedEdit} onChange={(e) => setForm({ ...form, titre: e.target.value })} required />
              </div>
              <div className="form-group">
                <label className="form-label">Description</label>
                <textarea className="textarea" rows={3} value={form.description} disabled={isPublishedEdit} onChange={(e) => setForm({ ...form, description: e.target.value })} required />
              </div>
              <div className="form-group">
                <label className="form-label">Description complémentaire</label>
                <textarea className="textarea" rows={2} value={form.descriptionComplementaire} onChange={(e) => setForm({ ...form, descriptionComplementaire: e.target.value })} />
              </div>
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Type</label>
                  <select className="select" value={form.type} disabled={isPublishedEdit} onChange={(e) => setForm({ ...form, type: e.target.value })}>
                    <option value="PFE">PFE (4-6 mois)</option>
                    <option value="STAGE_ETE">Stage Été (2-3 mois)</option>
                    <option value="STAGE_INITIATION">Stage Initiation (1-2 mois)</option>
                  </select>
                </div>
                <div className="form-group">
                  <label className="form-label">Durée (mois)</label>
                  <input className="input" type="number" min={1} max={12} value={form.dureeMois} disabled={isPublishedEdit} onChange={(e) => setForm({ ...form, dureeMois: Number(e.target.value) })} required />
                </div>
              </div>
              <div className="grid grid-3">
                <div className="form-group">
                  <label className="form-label">Date limite</label>
                  <input className="input" type="date" value={form.dateLimite} onChange={(e) => setForm({ ...form, dateLimite: e.target.value })} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Date début</label>
                  <input className="input" type="date" value={form.dateDebut} disabled={isPublishedEdit} onChange={(e) => setForm({ ...form, dateDebut: e.target.value })} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Date fin</label>
                  <input className="input" type="date" value={form.dateFin} disabled={isPublishedEdit} onChange={(e) => setForm({ ...form, dateFin: e.target.value })} required />
                </div>
              </div>
              <div className="grid grid-2">
                <div className="form-group">
                  <label className="form-label">Lieu</label>
                  <input className="input" value={form.lieu} disabled={isPublishedEdit} onChange={(e) => setForm({ ...form, lieu: e.target.value })} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Nombre de places</label>
                  <input className="input" type="number" min={1} value={form.nombrePlaces} disabled={isPublishedEdit} onChange={(e) => setForm({ ...form, nombrePlaces: Number(e.target.value) })} required />
                </div>
              </div>
              <div className="form-group">
                <label className="form-label">Compétences demandées</label>
                <input className="input" value={form.competencesDemandees} disabled={isPublishedEdit} onChange={(e) => setForm({ ...form, competencesDemandees: e.target.value })} />
              </div>
              <div className="form-group">
                <label className="form-label">Filières concernées (RG7)</label>
                <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
                  {filieres.map((f) => (
                    <label key={f.id} style={{ display: 'flex', alignItems: 'center', gap: 4, fontSize: '0.86rem' }}>
                      <input type="checkbox" disabled={isPublishedEdit} checked={form.filiereIds.includes(f.id)} onChange={() => toggleFiliere(f.id)} />
                      {f.code}
                    </label>
                  ))}
                </div>
              </div>
              {!editingOffre && (
                <div className="form-group">
                  <label style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: '0.88rem' }}>
                    <input type="checkbox" checked={form.soumettre} onChange={(e) => setForm({ ...form, soumettre: e.target.checked })} />
                    Soumettre directement pour validation
                  </label>
                </div>
              )}
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.5rem' }}>
                <button type="button" className="btn btn-outline" disabled={saving} onClick={closeModal}>Annuler</button>
                <button type="submit" className="btn btn-primary" disabled={saving}>
                  {saving ? 'Enregistrement...' : isRefusedEdit ? 'Corriger et remettre en brouillon' : 'Enregistrer'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
