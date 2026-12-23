import React, { useEffect, useState } from 'react';
import { BarChart, Bar, XAxis, YAxis, Tooltip, ResponsiveContainer, PieChart, Pie, Cell } from 'recharts';
import api, { getErrorMessage } from '../../api/client';
import { EmptyState } from '../../components/ui/EmptyState';
import { AnimatedCounter } from '../../components/AnimatedCounter';
import { DashboardSkeleton } from '../../components/Skeleton';

const COLORS = ['#22d3ee', '#818cf8', '#34d399', '#fbbf24', '#f472b6', '#38bdf8'];

export const CoordinateurDashboard: React.FC = () => {
  const [data, setData] = useState<any>(null);
  const [annees, setAnnees] = useState<any[]>([]);
  const [selectedAnneeId, setSelectedAnneeId] = useState<string>('');
  const [msg, setMsg] = useState('');

  const load = (anneeId = selectedAnneeId) => {
    const params = anneeId ? { anneeId } : undefined;
    api.get('/coordinateur/dashboard', { params }).then((r) => {
      setData(r.data);
      if (!anneeId && r.data?.annee?.id) {
        setSelectedAnneeId(String(r.data.annee.id));
      }
    });
  };

  useEffect(() => {
    api.get('/public/referentiels').then((r) => setAnnees(r.data.annees || []));
    load('');
  }, []);

  const handleYearChange = (id: string) => {
    setSelectedAnneeId(id);
    load(id);
  };

  const downloadFile = async (url: string, filename: string) => {
    const params = selectedAnneeId ? { anneeId: selectedAnneeId } : undefined;
    const res = await api.get(url, { params, responseType: 'blob' });
    const link = document.createElement('a');
    link.href = URL.createObjectURL(res.data);
    link.download = filename;
    link.click();
  };

  const cloturerAnnee = async () => {
    if (!data?.annee?.id || data.annee.cloturee) return;
    try {
      await api.post(`/coordinateur/annees/${data.annee.id}/cloturer`);
      setMsg('Année universitaire clôturée et archivée en lecture seule (RG48).');
      api.get('/public/referentiels').then((r) => setAnnees(r.data.annees || []));
      load(String(data.annee.id));
    } catch (err) {
      setMsg(getErrorMessage(err));
    }
  };

  if (!data) return <DashboardSkeleton />;

  return (
    <div>
      <div className="page-hero">
        <div>
          <div className="page-kicker">
            Télémétrie &amp; Pilotage · {data.annee?.libelle}{' '}
            {data.annee?.cloturee && <span className="badge badge-gray" style={{ marginLeft: 6 }}>Archivée (lecture seule)</span>}
          </div>
          <h2>Tableau de bord Coordinateur</h2>
        </div>
        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
          {annees.length > 0 && (
            <select
              className="select"
              style={{ width: 'auto', minWidth: 145 }}
              aria-label="Année universitaire"
              value={selectedAnneeId}
              onChange={(e) => handleYearChange(e.target.value)}
            >
              {annees.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.libelle} {a.cloturee ? '(Clôturée)' : a.active ? '(Active)' : ''}
                </option>
              ))}
            </select>
          )}
          <button className="btn btn-outline btn-sm" onClick={() => downloadFile('/coordinateur/exports/etudiants-sans-stage.csv', 'etudiants_sans_stage.csv')}>CSV Sans Stage</button>
          <button className="btn btn-outline btn-sm" onClick={() => downloadFile('/coordinateur/exports/conventions.xlsx', 'conventions.xlsx')}>Excel Conventions</button>
          <button className="btn btn-outline btn-sm" onClick={() => downloadFile('/coordinateur/exports/soutenances.xlsx', 'soutenances.xlsx')}>Excel Soutenances</button>
          <button className="btn btn-danger btn-sm" disabled={data.annee?.cloturee} onClick={cloturerAnnee}>
            {data.annee?.cloturee ? 'Année clôturée' : "Clôturer l'année"}
          </button>
        </div>
      </div>

      {msg && <div className="alert alert-success">{msg}</div>}

      <div className="split-analytics">
        <div className="surface-panel">
          <div className="page-kicker">Placement par filière (RG47)</div>
          <h3 style={{ marginBottom: '1rem' }}>Taux de placement (%)</h3>
          {!data.tauxPlacementParFiliere?.some((f: any) => Number(f.taux) > 0) ? (
            <EmptyState
              title="Aucun placement pour le moment"
              description="Le graphique apparaîtra dès qu'un étudiant de la filière aura un stage confirmé."
            />
          ) : (
          <ResponsiveContainer width="100%" height={260}>
            <BarChart data={data.tauxPlacementParFiliere}>
              <XAxis dataKey="filiere" stroke="var(--chart-axis)" />
              <YAxis unit="%" stroke="var(--chart-axis)" />
              <Tooltip
                contentStyle={{
                  background: 'var(--bg-elevated)',
                  border: '1px solid var(--border-strong)',
                  borderRadius: 8,
                  color: 'var(--ink-primary)',
                }}
              />
              <Bar dataKey="taux" fill="var(--accent)" radius={[6, 6, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
          )}
        </div>

        <div style={{ display: 'grid', gap: '0.85rem' }} className="stagger">
          <div className="kpi-cell">
            <span className="stat-label">Total Offres</span>
            <span className="stat-value"><AnimatedCounter value={data.totalOffres || 0} /></span>
          </div>
          <div className="kpi-cell">
            <span className="stat-label">Conventions générées</span>
            <span className="stat-value"><AnimatedCounter value={data.totalConventions || 0} /></span>
          </div>
          <div className="kpi-cell">
            <span className="stat-label">Entreprises en attente</span>
            <span className="stat-value" style={{ color: 'var(--warning-text)' }}><AnimatedCounter value={data.entreprisesEnAttente || 0} /></span>
          </div>
        </div>
      </div>

      <div className="grid grid-3">
        <div className="surface-panel">
          <h3 style={{ marginBottom: '0.75rem' }}>Offres par secteur</h3>
          <ResponsiveContainer width="100%" height={220}>
            <PieChart>
              <Pie data={data.offresParSecteur} dataKey="count" nameKey="secteur" innerRadius={42} outerRadius={70}>
                {data.offresParSecteur?.map((_: any, idx: number) => (
                  <Cell key={idx} fill={COLORS[idx % COLORS.length]} />
                ))}
              </Pie>
              <Tooltip
                contentStyle={{
                  background: 'var(--bg-elevated)',
                  border: '1px solid var(--border-strong)',
                  borderRadius: 8,
                  color: 'var(--ink-primary)',
                }}
              />
            </PieChart>
          </ResponsiveContainer>
          <ul className="chart-legend">
            {data.offresParSecteur?.map((s: any, idx: number) => (
              <li key={s.secteur}>
                <span className="chart-legend-dot" style={{ background: COLORS[idx % COLORS.length] }} aria-hidden="true" />
                <span>{s.secteur}</span>
                <span className="mono">{s.count}</span>
              </li>
            ))}
          </ul>
        </div>

        <div className="surface-panel">
          <h3 style={{ marginBottom: '0.75rem' }}>Répartition par ville</h3>
          <div className="feed-list">
            {data.offresParVille?.map((v: any) => (
              <div key={v.ville} className="feed-row" style={{ padding: '0.55rem 0.4rem' }}>
                <span>{v.ville}</span>
                <span className="mono" style={{ color: 'var(--cyan)', fontWeight: 700 }}>{v.count}</span>
              </div>
            ))}
          </div>
        </div>

        <div className="surface-panel">
          <h3 style={{ marginBottom: '0.75rem' }}>Charge des encadrants (max 8)</h3>
          <div style={{ display: 'grid', gap: '0.75rem' }}>
            {data.chargeEncadrants?.map((e: any) => {
              const pct = Math.min(100, (Number(e.charge) / 8) * 100);
              return (
                <div key={e.id}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.82rem', marginBottom: 4 }}>
                    <span>{e.enseignant}</span>
                    <span className="mono" style={{ color: 'var(--cyan)' }}>{e.charge} / 8</span>
                  </div>
                  <div style={{ height: 6, borderRadius: 999, background: 'var(--track-bg)', overflow: 'hidden' }}>
                    <div style={{ width: `${pct}%`, height: '100%', background: pct >= 100 ? 'var(--danger-text)' : 'var(--cyan)' }} />
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      </div>
    </div>
  );
};
