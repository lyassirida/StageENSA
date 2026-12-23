const LABELS: Record<string, string> = {
  STAGE_INITIATION: "Stage d'initiation",
  STAGE_ETE: "Stage d'été",
  PFE: 'PFE',
  ETUDIANT: 'Étudiant',
  ENTREPRISE: 'Entreprise',
  ENSEIGNANT: 'Enseignant',
  COORDINATEUR: 'Coordinateur',
};

/** Human-readable French label for a backend enum code. */
export const enumLabel = (code?: string | null) => (code ? LABELS[code] ?? code : '');
