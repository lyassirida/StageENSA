import dayjs from 'dayjs';
import 'dayjs/locale/fr';
import customParseFormat from 'dayjs/plugin/customParseFormat';

dayjs.extend(customParseFormat);
dayjs.locale('fr');

/** The API may serialize LocalDateTime as an ISO string or as a [year, month, day, …] array,
 *  and a few screens mix in DD/MM/YYYY — parse all of them, and never surface "Invalid Date". */
export const parseDate = (v: any): dayjs.Dayjs | null => {
  if (v == null || v === '') return null;
  if (Array.isArray(v)) {
    const [y, mo, d, h = 0, mi = 0, s = 0] = v.map(Number);
    if (!y || !mo || !d) return null;
    const dt = dayjs(new Date(y, mo - 1, d, h, mi, s));
    return dt.isValid() ? dt : null;
  }
  if (typeof v === 'number') {
    const dt = dayjs(v < 1e12 ? v * 1000 : v);
    return dt.isValid() ? dt : null;
  }
  const str = String(v).trim();
  const direct = dayjs(str);
  if (direct.isValid()) return direct;
  for (const f of ['DD/MM/YYYY HH:mm:ss', 'DD/MM/YYYY HH:mm', 'DD/MM/YYYY', 'DD-MM-YYYY']) {
    const dt = dayjs(str, f, true);
    if (dt.isValid()) return dt;
  }
  return null;
};

export const date = (v?: any) => { const d = parseDate(v); return d ? d.format('D MMM YYYY') : '—'; };
export const dateTime = (v?: any) => { const d = parseDate(v); return d ? d.format('D MMM YYYY à HH:mm') : '—'; };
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
/** One colour per jury role so the three functions are told apart at a glance. */
export const JURY_COLORS: Record<string, string> = {
  ENCADRANT: 'teal', PRESIDENT: 'orange', EXAMINATEUR: 'blue',
};
export const JURY_HEX: Record<string, string> = {
  ENCADRANT: '#0ca678', PRESIDENT: '#f08c00', EXAMINATEUR: '#1971c2',
};

export const STATUS: Record<string, [label: string, color: string]> = {
  BROUILLON: ['Brouillon', 'gray'], EN_ATTENTE: ['En attente', 'yellow'], PUBLIEE: ['Publiée', 'teal'],
  REFUSEE: ['Refusée', 'red'], CLOTUREE: ['Clôturée', 'gray'], SOUMISE: ['Envoyée', 'blue'],
  EN_EXAMEN: ['En examen', 'violet'], ENTRETIEN: ['Entretien', 'grape'], ACCEPTEE: ['Acceptée', 'teal'],
  RETIREE: ['Retirée', 'gray'], ANNULEE: ['Annulée', 'gray'], CONFIRMEE: ['Confirmée', 'teal'],
  A_VALIDER: ['À valider', 'yellow'], VALIDEE: ['Validée', 'blue'], SIGNEE: ['Signée', 'teal'],
  APPROUVEE: ['Approuvée', 'teal'],
};
