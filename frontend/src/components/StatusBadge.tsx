import React from 'react';

const STATUS_META: Record<string, { cls: string; label: string }> = {
  PUBLIEE: { cls: 'badge-green', label: 'Publiée' },
  VALIDEE: { cls: 'badge-green', label: 'Validée' },
  SIGNEE: { cls: 'badge-green', label: 'Signée' },
  CONFIRMEE: { cls: 'badge-green', label: 'Confirmée' },
  ACCEPTEE: { cls: 'badge-green', label: 'Acceptée' },
  APPROUVEE: { cls: 'badge-green', label: 'Approuvée' },
  EN_ATTENTE: { cls: 'badge-amber', label: 'En attente' },
  A_VALIDER: { cls: 'badge-amber', label: 'À valider' },
  EN_EXAMEN: { cls: 'badge-amber', label: 'En examen' },
  ENTRETIEN: { cls: 'badge-blue', label: 'Entretien' },
  SOUMISE: { cls: 'badge-blue', label: 'Soumise' },
  BROUILLON: { cls: 'badge-gray', label: 'Brouillon' },
  CLOTUREE: { cls: 'badge-gray', label: 'Clôturée' },
  RETIREE: { cls: 'badge-gray', label: 'Retirée' },
  PV_VERROUILLE: { cls: 'badge-gray', label: 'PV verrouillé' },
  ANNULEE: { cls: 'badge-red', label: 'Annulée' },
  REFUSEE: { cls: 'badge-red', label: 'Refusée' },
};

export const StatusBadge: React.FC<{ status: string }> = ({ status }) => {
  const meta = STATUS_META[status] || { cls: 'badge-gray', label: status };
  return (
    <span className={`badge ${meta.cls}`}>
      <span className="badge-dot" aria-hidden="true" />
      {meta.label}
    </span>
  );
};
