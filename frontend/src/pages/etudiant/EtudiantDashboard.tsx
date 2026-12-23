import { enumLabel } from '../../utils/labels';
import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Check } from 'lucide-react';
import api, { getErrorMessage } from '../../api/client';
import { StatusBadge } from '../../components/StatusBadge';
import { AnimatedCounter } from '../../components/AnimatedCounter';
import { useAuth } from '../../context/AuthContext';

interface EcheanceItem {
  type: string;
  titre: string;
  details: string;
  dateEcheance: string;
  enRetard: boolean;
}

interface EcheancesResponse {
  maxCandidaturesActives: number | null;
  delaiConfirmationJours: number | null;
  echeances: EcheanceItem[];
}

const DATE_ONLY_TYPES = new Set(['CONVENTION_SIGNATURE', 'RAPPORT_AVANCEMENT', 'CLOTURE_RAPPORTS']);

function formatEcheanceDate(item: EcheanceItem): string {
  const dt = new Date(item.dateEcheance);
  if (Number.isNaN(dt.getTime())) return item.dateEcheance;
  if (DATE_ONLY_TYPES.has(item.type)) {
    return dt.toLocaleDateString('fr-FR');
  }
  return dt.toLocaleString('fr-FR', { dateStyle: 'short', timeStyle: 'short' });
}

export const EtudiantDashboard: React.FC = () => {
  const { user } = useAuth();
  const [cands, setCands] = useState<any[]>([]);
  const [convs, setConvs] = useState<any[]>([]);
  const [echeancesData, setEcheancesData] = useState<EcheancesResponse | null>(null);
  const [echeancesLoading, setEcheancesLoading] = useState(true);
  const [echeancesError, setEcheancesError] = useState('');

  useEffect(() => {
    api.get('/candidatures/etudiant').then((r) => setCands(r.data));
    api.get('/conventions/etudiant').then((r) => setConvs(r.data));
    setEcheancesLoading(true);
    setEcheancesError('');
    api.get<EcheancesResponse>('/etudiant/echeances')
      .then((r) => setEcheancesData(r.data))
      .catch((err) => setEcheancesError(getErrorMessage(err)))
      .finally(() => setEcheancesLoading(false));
  }, []);

  const actives = cands.filter((c) => ['SOUMISE', 'EN_EXAMEN', 'ENTRETIEN'].includes(c.statut));
  const entretiens = cands.filter((c) => c.statut === 'ENTRETIEN');
  const acceptees = cands.filter((c) => c.statut === 'ACCEPTEE');
  const conv = convs[0];
  const maxCandidatures = echeancesData?.maxCandidaturesActives ?? null;
  const delaiConfirmation = echeancesData?.delaiConfirmationJours ?? null;
  const echeances = echeancesData?.echeances || [];

  return (
    <div>
      <div className="page-hero">
        <div>
          <div className="page-kicker">{user?.filiereCode} · {user?.anneeEtude}ème année</div>
          <h2>Bonjour {user?.prenom}, votre espace stage</h2>
        </div>
        <div style={{ display: 'flex', gap: '0.65rem', alignItems: 'center' }}>
          <Link to="/etudiant/profil" className="btn btn-outline btn-sm">Mon CV &amp; Profil</Link>
          <Link to="/etudiant/offres" className="btn btn-primary btn-sm">Explorer les offres <ArrowRight size={14} /></Link>
        </div>
      </div>

      <ol className="journey" aria-label="Votre parcours de stage">
        {[
          { label: 'Candidature envoyée', done: cands.length > 0 },
          { label: 'Offre confirmée', done: !!conv },
          { label: 'Convention validée', done: ['VALIDEE', 'SIGNEE'].includes(conv?.statut) },
          { label: 'Convention signée', done: conv?.statut === 'SIGNEE' },
        ].map((step, i, all) => {
          const current = !step.done && all.slice(0, i).every((s) => s.done);
          return (
            <li key={step.label} className={step.done ? 'done' : current ? 'current' : ''} aria-current={current ? 'step' : undefined}>
              <span className="journey-dot">{step.done ? <Check size={14} /> : i + 1}</span>
              <span>{step.label}</span>
            </li>
          );
        })}
      </ol>

      {acceptees.length > 0 && (
        <div className="alert alert-success" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem' }}>
          <span>
            Vous avez <strong>{acceptees.length} candidature(s) acceptée(s)</strong> !{' '}
            {delaiConfirmation != null
              ? `Confirmez votre choix sous ${delaiConfirmation} jour(s) (RG22).`
              : 'Confirmez votre choix depuis vos candidatures (RG22).'}
          </span>
          <Link to="/etudiant/candidatures" className="btn btn-success btn-sm">Confirmer maintenant</Link>
        </div>
      )}

      <div className="split-asymmetric">
        <div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: '0.85rem', marginBottom: '1.75rem' }} className="stagger">
            <div className="kpi-cell">
              <span className="stat-label">Candidatures actives</span>
              <span className="stat-value">
                <AnimatedCounter value={actives.length} />
                {maxCandidatures != null && (
                  <> <span style={{ fontSize: '0.95rem', color: 'var(--ink-muted)' }}>/ {maxCandidatures}</span></>
                )}
              </span>
            </div>
            <div className="kpi-cell">
              <span className="stat-label">Entretiens prévus</span>
              <span className="stat-value"><AnimatedCounter value={entretiens.length} /></span>
            </div>
            <div className="kpi-cell">
              <span className="stat-label">Acceptations</span>
              <span className="stat-value" style={{ color: acceptees.length > 0 ? 'var(--success-text)' : 'var(--cyan)' }}>
                <AnimatedCounter value={acceptees.length} />
              </span>
            </div>
          </div>

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
            <h3>Activité récente des candidatures</h3>
            <Link to="/etudiant/candidatures" style={{ fontSize: '0.82rem', color: 'var(--cyan)', textDecoration: 'none' }}>Tout voir →</Link>
          </div>

          <div className="feed-list">
            {cands.length === 0 && (
              <div style={{ padding: '1.5rem 0', color: 'var(--ink-muted)' }}>
                Aucune candidature envoyée. <Link to="/etudiant/offres" style={{ color: 'var(--cyan)' }}>Parcourir le catalogue</Link>.
              </div>
            )}
            {cands.slice(0, 6).map((c) => (
              <div key={c.id} className="feed-row">
                <div>
                  <div style={{ fontWeight: 600 }}>{c.offre.titre}</div>
                  <div style={{ fontSize: '0.8rem', color: 'var(--ink-muted)' }}>
                    {c.offre.entreprise.raisonSociale} · {enumLabel(c.offre.type)}
                  </div>
                </div>
                <StatusBadge status={c.statut} />
              </div>
            ))}
          </div>
        </div>

        <aside className="surface-panel surface-sticky">
          <div className="page-kicker">Convention &amp; Échéances</div>
          <h3 style={{ marginBottom: '1rem' }}>Suivi administratif</h3>

          {!conv ? (
            <div style={{ color: 'var(--ink-muted)', fontSize: '0.88rem' }}>
              <p style={{ marginBottom: '1rem' }}>Aucune convention générée pour le moment. Elle sera créée automatiquement dès la confirmation d'une offre acceptée (RG24).</p>
              <Link to="/etudiant/offres" className="btn btn-outline btn-sm" style={{ width: '100%', justifyContent: 'center' }}>Trouver un stage</Link>
            </div>
          ) : (
            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: '0.5rem', marginBottom: '0.75rem' }}>
                <strong style={{ fontSize: '0.95rem' }}>{conv.sujet}</strong>
                <StatusBadge status={conv.statut} />
              </div>
              <div style={{ fontSize: '0.84rem', color: 'var(--ink-secondary)', display: 'grid', gap: '0.45rem', marginBottom: '1.1rem' }}>
                <div><strong>Entreprise :</strong> {conv.entreprise.raisonSociale}</div>
                <div><strong>Période :</strong> {conv.dateDebut} → {conv.dateFin}</div>
                <div><strong>Encadrant :</strong> {conv.encadrant ? `${conv.encadrant.prenom} ${conv.encadrant.nom}` : 'À affecter'}</div>
              </div>
              <Link to="/etudiant/convention" className="btn btn-primary btn-sm" style={{ width: '100%', justifyContent: 'center' }}>
                Ouvrir ma convention
              </Link>
            </div>
          )}

          <div style={{ marginTop: '1.25rem', paddingTop: '1.1rem', borderTop: '1px solid var(--border-hairline)' }}>
            <h3 style={{ marginBottom: '0.7rem' }}>Prochaines échéances</h3>
            {echeancesLoading && (
              <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>Chargement des échéances...</p>
            )}
            {!echeancesLoading && echeancesError && (
              <div className="alert alert-error" style={{ marginBottom: 0 }}>{echeancesError}</div>
            )}
            {!echeancesLoading && !echeancesError && echeances.length === 0 && (
              <p style={{ fontSize: '0.84rem', color: 'var(--ink-muted)' }}>Aucune échéance à venir.</p>
            )}
            {!echeancesLoading && !echeancesError && echeances.length > 0 && (
              <div style={{ display: 'grid', gap: '0.6rem' }}>
                {echeances.map((item, idx) => (
                  <div
                    key={`${item.type}-${idx}`}
                    style={{
                      background: 'var(--bg-inset)',
                      border: `1px solid ${item.enRetard ? 'var(--danger-border)' : 'var(--border-hairline)'}`,
                      borderRadius: 'var(--radius-sm)',
                      padding: '0.6rem 0.75rem',
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.4rem', marginBottom: '0.2rem', flexWrap: 'wrap' }}>
                      <span className={`badge ${item.enRetard ? 'badge-red' : 'badge-blue'}`}>
                        <span className="badge-dot" aria-hidden="true" />
                        {item.enRetard ? 'En retard' : 'À venir'}
                      </span>
                      <span className="mono" style={{ fontSize: '0.72rem', color: 'var(--ink-muted)' }}>
                        {formatEcheanceDate(item)}
                      </span>
                    </div>
                    <div style={{ fontSize: '0.84rem', fontWeight: 600, color: 'var(--ink-primary)' }}>{item.titre}</div>
                    {item.details && (
                      <div style={{ fontSize: '0.77rem', color: 'var(--ink-muted)', marginTop: '0.15rem' }}>{item.details}</div>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        </aside>
      </div>
    </div>
  );
};
