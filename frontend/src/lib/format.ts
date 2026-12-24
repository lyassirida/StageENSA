import dayjs from 'dayjs';
import 'dayjs/locale/fr';
import customParseFormat from 'dayjs/plugin/customParseFormat';

dayjs.extend(customParseFormat);
dayjs.locale('fr');

export const date = (v?: string | null) => (v ? dayjs(v).format('D MMM YYYY') : '—');
export const dateTime = (v?: string | null) => (v ? dayjs(v).format('D MMM YYYY à HH:mm') : '—');
export const fullName = (p?: { prenom?: string; nom?: string } | null) =>
  p ? [p.prenom, p.nom].filter(Boolean).join(' ') : '—';
export const initials = (name: string) =>
  name.split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0]!.toUpperCase()).join('');

export const TYPES: Record<string, string> = {
  STAGE_INITIATION: 'Initiation', STAGE_ETE: "Stage d'été", PFE: 'PFE',
};
export const ROLES: Record<string, string> = {
  ETUDIANT: 'Étudiant', ENTREPRISE: 'Entreprise', ENSEIGNANT: 'Enseignant', COORDINATEUR: 'Coordinateur',
};
export const JURY: Record<string, string> = {
  ENCADRANT: 'Encadrant', PRESIDENT: 'Président', EXAMINATEUR: 'Examinateur',
};

export const STATUS: Record<string, [label: string, color: string]> = {
  BROUILLON: ['Brouillon', 'gray'], EN_ATTENTE: ['En attente', 'yellow'], PUBLIEE: ['Publiée', 'teal'],
  REFUSEE: ['Refusée', 'red'], CLOTUREE: ['Clôturée', 'gray'], SOUMISE: ['Envoyée', 'blue'],
  EN_EXAMEN: ['En examen', 'violet'], ENTRETIEN: ['Entretien', 'grape'], ACCEPTEE: ['Acceptée', 'teal'],
  RETIREE: ['Retirée', 'gray'], ANNULEE: ['Annulée', 'gray'], CONFIRMEE: ['Confirmée', 'teal'],
  A_VALIDER: ['À valider', 'yellow'], VALIDEE: ['Validée', 'blue'], SIGNEE: ['Signée', 'teal'],
  APPROUVEE: ['Approuvée', 'teal'],
};
