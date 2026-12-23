import { enumLabel } from '../../utils/labels';
import React, { useEffect, useState } from 'react';
import api from '../../api/client';

const LOCKED_RG41_KEYS = new Set(['POIDS_JURY_PFE', 'POIDS_TUTEUR_PFE']);

export const CoordinateurAdmin: React.FC = () => {
  const [params, setParams] = useState<any[]>([]);
  const [paramDrafts, setParamDrafts] = useState<Record<string, string>>({});
  const [historique, setHistorique] = useState<any[]>([]);
  const [comptes, setComptes] = useState<any[]>([]);
  const [msg, setMsg] = useState('');
  const [errorMsg, setErrorMsg] = useState('');

  const load = () => {
    api.get('/coordinateur/parametres').then((r) => {
      setParams(r.data);
      const nextDrafts: Record<string, string> = {};
      r.data.forEach((p: any) => { nextDrafts[p.cle] = p.valeur; });
      setParamDrafts(nextDrafts);
    });
    api.get('/coordinateur/historique').then((r) => setHistorique(r.data));
    api.get('/coordinateur/comptes').then((r) => setComptes(r.data));
  };
  useEffect(() => { load(); }, []);

  const toggleActif = async (id: number, actif: boolean) => {
    try {
      await api.patch(`/coordinateur/comptes/${id}/actif`, null, { params: { actif } });
      setErrorMsg('');
      setMsg(`Compte #${id} ${actif ? 'activé' : 'désactivé'} (F1.7, RG5).`);
      load();
    } catch (err: any) {
      setMsg('');
      setErrorMsg(err?.response?.data?.message || 'Action non autorisée.');
    }
  };

  const updateParam = async (cle: string, valeur: string, previousValue: string) => {
    try {
      await api.put(`/coordinateur/parametres/${cle}`, { valeur });
      setErrorMsg('');
      setMsg(`Paramètre ${cle} mis à jour.`);
      load();
    } catch (err: any) {
      setMsg('');
      setParamDrafts((prev) => ({ ...prev, [cle]: previousValue }));
      setErrorMsg(err?.response?.data?.message || `Impossible de mettre à jour le paramètre ${cle}.`);
    }
  };

  return (
    <div className="grid" style={{ gap: '1.25rem' }}>
      <h2>Paramètres Métier (RG46) & Journal d'Audit (RG45)</h2>
      {msg && <div className="alert alert-success">{msg}</div>}
      {errorMsg && <div className="alert alert-error">{errorMsg}</div>}

      <div className="card table-wrap">
        <h3 style={{ marginBottom: '0.75rem' }}>Paramètres configurables</h3>
        <table>
          <thead><tr><th>Clé</th><th>Description</th><th>Valeur</th></tr></thead>
          <tbody>
            {params.map((p) => {
              const locked = LOCKED_RG41_KEYS.has(p.cle);
              return (
                <tr key={p.cle}>
                  <td><code>{p.cle}</code></td>
                  <td>{p.description}{locked ? ' (fixé par RG41)' : ''}</td>
                  <td>
                    <input
                      className="input"
                      style={{ width: 100 }}
                      value={paramDrafts[p.cle] ?? p.valeur}
                      disabled={locked}
                      title={locked ? 'Pondération fixée par la règle RG41 (60 % jury / 40 % tuteur)' : undefined}
                      onChange={(e) => setParamDrafts((prev) => ({ ...prev, [p.cle]: e.target.value }))}
                      onBlur={() => {
                        const nextValue = paramDrafts[p.cle] ?? p.valeur;
                        if (!locked && nextValue !== p.valeur) {
                          updateParam(p.cle, nextValue, p.valeur);
                        }
                      }}
                    />
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      <div className="card table-wrap">
        <h3 style={{ marginBottom: '0.75rem' }}>Activation / Désactivation des comptes (F1.7, RG5)</h3>
        <table>
          <thead><tr><th>Nom</th><th>Email</th><th>Rôle</th><th>Statut</th><th>Action</th></tr></thead>
          <tbody>
            {comptes.filter((c) => c.role !== 'COORDINATEUR').slice(0, 20).map((c) => (
              <tr key={c.id}>
                <td>{c.prenom} {c.nom}</td>
                <td>{c.email}</td>
                <td><span className="badge badge-blue">{enumLabel(c.role)}</span></td>
                <td><span className={`badge ${c.actif ? 'badge-green' : 'badge-red'}`}>{c.actif ? 'ACTIF' : 'DÉSACTIVÉ'}</span></td>
                <td>
                  <button className={`btn btn-sm ${c.actif ? 'btn-danger' : 'btn-success'}`} onClick={() => toggleActif(c.id, !c.actif)}>
                    {c.actif ? 'Désactiver' : 'Activer'}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card table-wrap">
        <h3 style={{ marginBottom: '0.75rem' }}>Journal des validations et refus (F7.5)</h3>
        <table>
          <thead><tr><th>Date</th><th>Entité</th><th>Action</th><th>Acteur</th><th>Motif</th></tr></thead>
          <tbody>
            {historique.map((h) => (
              <tr key={h.id}>
                <td>{new Date(h.dateAction).toLocaleString('fr-FR')}</td>
                <td>{h.entiteType} #{h.entiteId}</td>
                <td><strong>{h.action}</strong></td>
                <td>{h.acteur?.prenom} {h.acteur?.nom}</td>
                <td>{h.motif || '-'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
