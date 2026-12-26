/**
 * Offline preview: when no server answers (static hosting, design review), the app keeps running on the
 * sample data below. It is only entered when a request fails at the network level — never when a server
 * answers, even with an error — and the shell shows an "Aperçu" label the whole time.
 */
import type { Role } from '../app/auth';

const DAY = 86_400_000;
const iso = (offset: number) => new Date(Date.now() + offset * DAY).toISOString().slice(0, 10);
const ROLE_KEY = 'stage-demo-role';

const users: Record<Role, any> = {
  ETUDIANT: { id: 1, email: 'salma.benali@etu.ensa.ma', nom: 'Benali', prenom: 'Salma', role: 'ETUDIANT', validee: true, filiereCode: 'GI', anneeEtude: 5 },
  ENTREPRISE: { id: 2, email: 'stages@atlas-software.ma', nom: '', prenom: '', role: 'ENTREPRISE', raisonSociale: 'Atlas Software', validee: true },
  ENSEIGNANT: { id: 3, email: 'a.naciri@ensa.ma', nom: 'Naciri', prenom: 'Adil', role: 'ENSEIGNANT' },
  COORDINATEUR: { id: 4, email: 'coord.iid@ensa.ma', nom: 'El Idrissi', prenom: 'Imane', role: 'COORDINATEUR' },
};

const companies = {
  atlas: { id: 1, raisonSociale: 'Atlas Software', ville: 'Casablanca', secteur: 'Services logiciels' },
  rif: { id: 2, raisonSociale: 'RifData', ville: 'Rabat', secteur: 'Data & Cloud' },
  oasis: { id: 3, raisonSociale: 'Oasis Telecom', ville: 'Casablanca', secteur: 'Télécoms' },
  zenith: { id: 4, raisonSociale: 'Zenith Digital', ville: 'Marrakech', secteur: 'Agence digitale' },
  secure: { id: 5, raisonSociale: 'SecureWay', ville: 'Rabat', secteur: 'Cybersécurité' },
  omega: { id: 6, raisonSociale: 'Institut Omega', ville: 'Khouribga', secteur: 'Intelligence artificielle' },
};

type Offer = ReturnType<typeof offer>;
function offer(id: number, titre: string, type: string, lieu: string, entreprise: any, extra: Partial<{ places: number; duree: number; limite: number; debut: number; fin: number; competences: string; description: string; statut: string }> = {}) {
  const debut = extra.debut ?? 37, fin = extra.fin ?? 196;
  return {
    id, titre, type, lieu, entreprise, nombrePlaces: extra.places ?? 2, dureeMois: extra.duree ?? 6,
    dateDebut: iso(debut), dateFin: iso(fin), dateLimite: iso(extra.limite ?? 20), statut: extra.statut ?? 'PUBLIEE',
    competencesDemandees: extra.competences ?? 'Java, Spring Boot, Angular, PostgreSQL',
    description: extra.description ?? `${titre} au sein de l’équipe de ${entreprise.raisonSociale}. Vous participez à un projet réel, encadré par un tuteur expérimenté, avec une restitution finale.`,
    descriptionComplementaire: '', filieresConcernees: [{ id: 1, code: 'GI' }, { id: 2, code: 'GD' }],
  };
}

const offers: Offer[] = [
  offer(1, 'Développeur Full Stack Java / Angular', 'PFE', 'Casablanca', companies.atlas, { places: 3 }),
  offer(2, 'Stage Data Engineering — pipelines décisionnels', 'PFE', 'Rabat', companies.rif, { competences: 'Python, SQL, Airflow, dbt' }),
  offer(3, 'Stagiaire QA Automation', 'STAGE_ETE', 'Casablanca', companies.oasis, { duree: 2, debut: 150, fin: 200, limite: 45, competences: 'Testing, Cypress, Git' }),
  offer(4, 'Développeur Mobile Flutter', 'PFE', 'Marrakech', companies.zenith, { competences: 'Flutter, Dart, REST' }),
  offer(5, 'Assistant ingénieur DevOps', 'STAGE_INITIATION', 'Casablanca', companies.atlas, { places: 1, duree: 1, debut: 120, fin: 150, limite: 60, competences: 'Linux, Docker, Git' }),
  offer(6, 'Analyste cybersécurité — audit et durcissement', 'PFE', 'Rabat', companies.secure, { competences: 'Réseaux, Linux, OWASP' }),
  offer(7, 'Stage Business Intelligence', 'STAGE_ETE', 'Casablanca', { id: 7, raisonSociale: 'Banque Atlas', ville: 'Casablanca', secteur: 'Banque' }, { duree: 3, debut: 150, fin: 210, limite: 55, competences: 'SQL, Power BI, Excel' }),
  offer(8, 'Stagiaire Machine Learning — vision par ordinateur', 'PFE', 'Khouribga', companies.omega, { competences: 'Python, PyTorch, OpenCV' }),
  offer(9, 'Développeur .NET / C#', 'PFE', 'Fès', { id: 8, raisonSociale: 'Soltana Tech', ville: 'Fès', secteur: 'Services logiciels' }, { competences: 'C#, .NET, SQL Server' }),
  offer(10, 'Stage réseau et infrastructure', 'STAGE_INITIATION', 'Khouribga', companies.oasis, { places: 1, duree: 1, debut: 125, fin: 155, limite: 70, competences: 'Cisco, TCP/IP, Linux' }),
  offer(11, 'Développeur Front-end React', 'PFE', 'Rabat', companies.rif, { competences: 'React, TypeScript, CSS' }),
  offer(12, 'Stagiaire ERP / SAP', 'STAGE_ETE', 'Tanger', { id: 9, raisonSociale: 'Maghreb Industries', ville: 'Tanger', secteur: 'Industrie' }, { duree: 2, debut: 150, fin: 210, limite: 40, competences: 'SAP, Logistique' }),
  offer(13, 'Développeur Backend Go', 'PFE', 'Casablanca', companies.atlas, { statut: 'EN_ATTENTE', places: 1 }),
  offer(14, 'Stage test logiciel embarqué', 'STAGE_ETE', 'Tanger', { id: 9, raisonSociale: 'Maghreb Industries', ville: 'Tanger', secteur: 'Industrie' }, { statut: 'BROUILLON', duree: 2 }),
];

const students = {
  salma: { id: 1, prenom: 'Salma', nom: 'Benali', email: 'salma.benali@etu.ensa.ma', filiereCode: 'GI', filiere: { code: 'GI' }, anneeEtude: 5, telephone: '0661 23 45 67', competences: 'Java, Spring Boot, Angular, PostgreSQL', liensProfessionnels: 'github.com/salma-benali · linkedin.com/in/salma-benali', validee: true, statutValidation: 'VALIDEE', numeroEtudiant: 'GI2513' },
  youssef: { id: 2, prenom: 'Youssef', nom: 'El Amrani', email: 'youssef.elamrani@etu.ensa.ma', filiereCode: 'GI', filiere: { code: 'GI' }, anneeEtude: 4, telephone: '0662 11 22 33', competences: 'Python, Docker, Linux', validee: false, statutValidation: 'EN_ATTENTE', numeroEtudiant: 'GI2417' },
  imane: { id: 3, prenom: 'Imane', nom: 'Tazi', email: 'imane.tazi@etu.ensa.ma', filiereCode: 'GD', filiere: { code: 'GD' }, anneeEtude: 5, telephone: '0663 44 55 66', competences: 'SQL, Power BI, Python', validee: false, statutValidation: 'EN_ATTENTE', numeroEtudiant: 'GD2508' },
  mehdi: { id: 4, prenom: 'Mehdi', nom: 'Chraibi', email: 'mehdi.chraibi@etu.ensa.ma', filiereCode: 'GI', filiere: { code: 'GI' }, anneeEtude: 5, telephone: '0664 77 88 99', competences: 'Flutter, Dart, Firebase', validee: true, statutValidation: 'VALIDEE', numeroEtudiant: 'GI2502' },
  khadija: { id: 5, prenom: 'Khadija', nom: 'Berrada', email: 'khadija.berrada@etu.ensa.ma', filiereCode: 'GI', filiere: { code: 'GI' }, anneeEtude: 5, telephone: '0665 10 20 30', competences: 'React, TypeScript, Figma', validee: true, statutValidation: 'VALIDEE', numeroEtudiant: 'GI2521' },
};

const teachers = [
  { id: 3, prenom: 'Adil', nom: 'Naciri', email: 'a.naciri@ensa.ma', specialite: 'Génie logiciel', departement: 'Génie Informatique', telephone: '0661 00 11 22', actif: true },
  { id: 6, prenom: 'Fatima', nom: 'Zahraoui', email: 'f.zahraoui@ensa.ma', specialite: 'Data science', departement: 'Génie Informatique', telephone: '', actif: true },
  { id: 7, prenom: 'Rachid', nom: 'Lahlou', email: 'r.lahlou@ensa.ma', specialite: 'Réseaux', departement: 'Télécoms', telephone: '', actif: true },
  { id: 8, prenom: 'Samira', nom: 'Amrani', email: 's.amrani@ensa.ma', specialite: 'Systèmes embarqués', departement: 'Génie Électrique', telephone: '', actif: true },
  { id: 9, prenom: 'Karim', nom: 'Bennis', email: 'k.bennis@ensa.ma', specialite: 'Génie industriel', departement: 'Génie Industriel', telephone: '', actif: false },
];

function convention(id: number, etudiant: any, entreprise: any, statut: string, extra: Partial<{ sujet: string; encadrant: any; type: string; debut: number; fin: number }> = {}) {
  return {
    id, numeroUnique: `ENSK-2026-2027-00${id}`, statut, etudiant, entreprise,
    sujet: extra.sujet ?? 'Modernisation d’une plateforme de gestion logistique',
    missions: 'Analyser l’existant, proposer une architecture, développer les modules clés et rédiger la documentation.',
    dateDebut: iso(extra.debut ?? 37), dateFin: iso(extra.fin ?? 196),
    encadrant: extra.encadrant ?? null, tuteurEntreprise: 'Mme Khadija Bennis', tuteurEmail: 'k.bennis@atlas-software.ma', tuteurTelephone: '0661 23 45 67',
    pdfDisponible: statut !== 'BROUILLON', signedPdfDisponible: statut === 'SIGNEE', motifRefus: null,
    candidature: { offre: { titre: extra.sujet ?? 'Modernisation d’une plateforme de gestion logistique', type: extra.type ?? 'PFE' } },
  };
}

const store: Record<string, any[]> = {};
function seed() {
  const now = Date.now();
  const stamp = (days: number, time = '09:12:00') => { const d = new Date(now - days * DAY); const [h, mi, s] = time.split(':').map(Number); d.setHours(h, mi, s, 0); return d.toISOString().replace('Z', ''); };
  store['/notifications'] = [
    { id: 1, titre: 'Entretien planifié', message: 'Zenith Digital vous reçoit le 5 janvier à 14h00 (visio).', lue: false, dateCreation: stamp(0) },
    { id: 2, titre: 'Candidature en examen', message: 'Votre candidature chez Atlas Software est en cours d’examen.', lue: false, dateCreation: stamp(1) },
    { id: 3, titre: 'Nouvelle offre publiée', message: '« Stagiaire Machine Learning » à Khouribga correspond à votre filière.', lue: true, dateCreation: stamp(3) },
    { id: 4, titre: 'Convention signée disponible', message: 'La version signée de votre convention est téléchargeable.', lue: true, dateCreation: stamp(9) },
    { id: 5, titre: 'Rapport d’avancement commenté', message: 'Pr. Naciri a commenté votre rapport n° 1.', lue: true, dateCreation: stamp(12) },
    { id: 6, titre: 'Bienvenue sur StageENSA', message: 'Votre compte a été validé par le coordinateur.', lue: true, dateCreation: stamp(40) },
  ];
  store['/candidatures/etudiant'] = [
    { id: 11, statut: 'CONFIRMEE', dateCandidature: stamp(60, '10:00:00'), offre: { id: 1, titre: offers[0].titre, entreprise: companies.atlas }, entretien: null, motifRefus: null },
    { id: 12, statut: 'SOUMISE', dateCandidature: stamp(2, '11:30:00'), offre: { id: 2, titre: offers[1].titre, entreprise: companies.rif }, entretien: null, motifRefus: null },
    { id: 13, statut: 'EN_EXAMEN', dateCandidature: stamp(6, '09:05:00'), offre: { id: 8, titre: offers[7].titre, entreprise: companies.omega }, entretien: null, motifRefus: null },
    { id: 14, statut: 'ENTRETIEN', dateCandidature: stamp(4, '16:40:00'), offre: { id: 4, titre: offers[3].titre, entreprise: companies.zenith }, entretien: { dateHeure: new Date(now + 10 * DAY).toISOString().replace('Z', ''), lieuOuLien: 'Visioconférence · lien envoyé par e-mail', notes: 'Préparer une présentation de 5 minutes d’un projet réalisé.' }, motifRefus: null },
    { id: 15, statut: 'REFUSEE', dateCandidature: stamp(30, '14:20:00'), offre: { id: 6, titre: offers[5].titre, entreprise: companies.secure }, entretien: null, motifRefus: 'Profil recherché : expérience confirmée des audits réseau.' },
  ];
  store['/conventions/etudiant'] = [convention(501, students.salma, companies.atlas, 'SIGNEE', { encadrant: teachers[0] })];
  store['/candidatures/entreprise'] = [
    { id: 21, statut: 'SOUMISE', dateCandidature: stamp(0, '10:02:00'), etudiant: students.mehdi, offre: { id: 1, titre: offers[0].titre } },
    { id: 22, statut: 'SOUMISE', dateCandidature: stamp(1, '09:48:00'), etudiant: students.khadija, offre: { id: 1, titre: offers[0].titre } },
    { id: 23, statut: 'SOUMISE', dateCandidature: stamp(2, '17:15:00'), etudiant: students.youssef, offre: { id: 13, titre: offers[12].titre } },
    { id: 24, statut: 'EN_EXAMEN', dateCandidature: stamp(5, '11:00:00'), etudiant: students.imane, offre: { id: 1, titre: offers[0].titre } },
    { id: 25, statut: 'ENTRETIEN', dateCandidature: stamp(8, '15:30:00'), etudiant: { ...students.salma, id: 6 }, offre: { id: 1, titre: offers[0].titre }, entretien: { dateHeure: new Date(now + 4 * DAY).toISOString().replace('Z', ''), lieuOuLien: 'Bureau Casablanca, 12 rue Atlas', notes: '' } },
    { id: 26, statut: 'ACCEPTEE', dateCandidature: stamp(14, '10:10:00'), etudiant: { ...students.khadija, id: 7, prenom: 'Anas', nom: 'Skalli', email: 'anas.skalli@etu.ensa.ma' }, offre: { id: 11, titre: offers[10].titre } },
    { id: 27, statut: 'REFUSEE', dateCandidature: stamp(20, '13:00:00'), etudiant: { ...students.youssef, id: 8, prenom: 'Hajar', nom: 'Moutaouakil', email: 'hajar.moutaouakil@etu.ensa.ma' }, offre: { id: 1, titre: offers[0].titre }, motifRefus: 'CV ne correspondant pas au profil demandé.' },
  ];
  store['/conventions/entreprise'] = [
    convention(501, students.salma, companies.atlas, 'SIGNEE', { encadrant: teachers[0] }),
    convention(502, students.khadija, companies.atlas, 'A_VALIDER', { sujet: 'Tableau de bord de suivi qualité' }),
  ];
  store['/conventions/enseignant'] = [
    convention(501, students.salma, companies.atlas, 'SIGNEE', { encadrant: teachers[0] }),
    convention(503, students.mehdi, companies.zenith, 'SIGNEE', { sujet: 'Application mobile de suivi terrain', encadrant: teachers[0], debut: 45, fin: 200 }),
    convention(504, students.khadija, companies.rif, 'VALIDEE', { sujet: 'Portail données ouvertes', encadrant: teachers[0], debut: 50, fin: 210 }),
    convention(505, { ...students.imane, id: 9 }, companies.secure, 'A_VALIDER', { sujet: 'Outil d’inventaire des accès réseau', encadrant: teachers[0], debut: 55, fin: 215 }),
    convention(506, { ...students.youssef, id: 10 }, companies.oasis, 'SIGNEE', { sujet: 'Supervision d’un parc de bornes Wi-Fi', encadrant: teachers[0], type: 'STAGE_ETE', debut: 150, fin: 200 }),
  ];
  store['/conventions/coordinateur'] = [
    ...store['/conventions/enseignant'],
    convention(507, { ...students.salma, id: 11, prenom: 'Yassine', nom: 'Bouhaddou', email: 'yassine.bouhaddou@etu.ensa.ma' }, companies.rif, 'A_VALIDER', { sujet: 'Pipeline de données météorologiques', debut: 52, fin: 212 }),
    convention(508, { ...students.salma, id: 12, prenom: 'Nada', nom: 'Fassi', email: 'nada.fassi@etu.ensa.ma' }, companies.omega, 'VALIDEE', { sujet: 'Détection d’anomalies sur des séries temporelles', debut: 48, fin: 208 }),
  ];
  store['/conventions/avenants'] = [
    { id: 61, statut: 'EN_ATTENTE', etudiantNom: 'Mehdi Chraibi', entrepriseNom: 'Zenith Digital', objetModification: 'Prolongation de la date de fin de 2 semaines', dateDemande: iso(-3) },
  ];
  const jury = (s: any, roles: [string, number, number | null][]) => roles.map(([role, tid, note], i) => ({ id: s * 10 + i, roleJury: role, enseignant: teachers.find((t) => t.id === tid), note }));
  store['/soutenances'] = [
    { id: 701, dateSoutenance: iso(18), heureDebut: '09:00:00', salle: { id: 1, nom: 'Salle A101' }, pvValide: false, noteFinale: null, mention: null, notesVerrouillees: false,
      convention: { id: 503, etudiant: students.mehdi, sujet: 'Application mobile de suivi terrain' }, jury: jury(701, [['ENCADRANT', 3, 15], ['PRESIDENT', 6, 14], ['EXAMINATEUR', 7, null]]) },
    { id: 702, dateSoutenance: iso(22), heureDebut: '10:30:00', salle: { id: 2, nom: 'Amphi B' }, pvValide: false, noteFinale: null, mention: null, notesVerrouillees: false,
      convention: { id: 504, etudiant: students.khadija, sujet: 'Portail données ouvertes' }, jury: jury(702, [['ENCADRANT', 3, null], ['PRESIDENT', 7, 16], ['EXAMINATEUR', 8, 13]]) },
    { id: 703, dateSoutenance: iso(-160), heureDebut: '14:00:00', salle: { id: 1, nom: 'Salle A101' }, pvValide: true, noteFinale: 15.5, mention: 'Très bien', notesVerrouillees: true,
      convention: { id: 599, etudiant: { ...students.salma, id: 20, prenom: 'Othmane', nom: 'Lahlou', email: 'othmane.lahlou@etu.ensa.ma' }, sujet: 'Prédiction de la consommation électrique' }, jury: jury(703, [['ENCADRANT', 3, 16], ['PRESIDENT', 6, 15], ['EXAMINATEUR', 8, 15.5]]) },
  ];
  store['/soutenances/enseignant'] = store['/soutenances'];
  store['/soutenances/demandes-modification'] = [
    { id: 81, statut: 'EN_ATTENTE', motif: 'Erreur de saisie sur la note technique', nouvelleNote: 15, demandeur: teachers[7 - 7], soutenance: { convention: { etudiant: students.mehdi } } },
  ];
  store['/soutenances/mes-demandes-modification'] = [
    { id: 82, statut: 'EN_ATTENTE', motif: 'Erreur de saisie sur la note technique', nouvelleNote: 15, soutenance: { convention: { etudiant: { ...students.salma, id: 20, prenom: 'Othmane', nom: 'Lahlou' } } } },
  ];
  store['/suivi/conventions/501/rapports'] = [
    { id: 91, titre: 'Rapport d’avancement n° 1', resume: 'Cadrage du besoin, recensement des modules existants et choix techniques.', estFinal: false, dateDepot: iso(-12), fichierDisponible: true,
      commentaires: [{ id: 1, auteur: teachers[0], contenu: 'Bon cadrage. Précisez le périmètre du lot 2 pour le prochain rapport.', dateCommentaire: iso(-10) }] },
  ];
  store['/coordinateur/etudiants'] = [students.salma, students.youssef, students.imane, students.mehdi, students.khadija];
  store['/coordinateur/entreprises'] = [
    { id: 1, raisonSociale: 'Atlas Software', email: 'stages@atlas-software.ma', validee: true, motifRefus: null, secteur: 'Services logiciels', ville: 'Casablanca', responsable: 'Khadija Bennis', telephone: '0522 00 11 22' },
    { id: 10, raisonSociale: 'GreenVolt Energy', email: 'contact@greenvolt.ma', validee: false, motifRefus: null, secteur: 'Énergie', ville: 'Benguerir', responsable: 'Mehdi Alaoui', telephone: '0525 00 33 44' },
    { id: 11, raisonSociale: 'Clinique Andalous', email: 'rh@andalous.ma', validee: false, motifRefus: null, secteur: 'Santé', ville: 'Marrakech', responsable: 'Salma Cherkaoui', telephone: '0524 00 55 66' },
  ];
  store['/offres/en-attente'] = offers.filter((o) => o.statut === 'EN_ATTENTE');
  store['/offres/toutes'] = offers;
  store['/offres/entreprise'] = [offers[0], offers[12], { ...offers[4], statut: 'REFUSEE', motifRefus: 'Description trop générale : précisez les missions.' }, { ...offers[13], statut: 'BROUILLON' }];
  store['/coordinateur/enseignants'] = teachers;
  store['/coordinateur/comptes'] = [
    ...Object.values(users).map((u) => ({ ...u, actif: true })),
    ...[students.youssef, students.imane].map((s) => ({ ...s, role: 'ETUDIANT', actif: true })),
    { ...teachers[4], role: 'ENSEIGNANT', actif: false },
  ];
  store['/coordinateur/parametres'] = [
    { cle: 'POIDS_JURY_PFE', valeur: '0.6', description: 'Poids du jury dans la note finale de PFE' },
    { cle: 'POIDS_TUTEUR_PFE', valeur: '0.4', description: 'Poids du tuteur entreprise dans la note finale de PFE' },
    { cle: 'MAX_CANDIDATURES_ACTIVES', valeur: '5', description: 'Nombre de candidatures actives autorisées par étudiant' },
    { cle: 'DELAI_RAPPORT_APRES_FIN', valeur: '15', description: 'Jours pour déposer un rapport après la fin du stage' },
  ];
  store['/coordinateur/historique'] = [
    { id: 1, dateAction: stamp(-1, '10:15:00'), action: 'VALIDATION_OFFRE', entiteType: 'Offre', entiteId: 1, acteur: users.COORDINATEUR, motif: null },
    { id: 2, dateAction: stamp(-3, '09:40:00'), action: 'VALIDATION_ETUDIANT', entiteType: 'Etudiant', entiteId: 1, acteur: users.COORDINATEUR, motif: null },
    { id: 3, dateAction: stamp(-6, '14:05:00'), action: 'REFUS_CONVENTION', entiteType: 'Convention', entiteId: 480, acteur: users.COORDINATEUR, motif: 'Missions insuffisamment détaillées.' },
    { id: 4, dateAction: stamp(-12, '11:30:00'), action: 'AFFECTATION_ENCADRANT', entiteType: 'Convention', entiteId: 501, acteur: users.COORDINATEUR, motif: null },
    { id: 5, dateAction: stamp(-30, '16:00:00'), action: 'CLOTURE_ANNEE', entiteType: 'Annee', entiteId: 2, acteur: users.COORDINATEUR, motif: null },
  ];
}

const referentiels = () => ({
  annees: [{ id: 3, libelle: '2026–2027', active: true }, { id: 2, libelle: '2025–2026', active: false }],
  filieres: [{ id: 1, code: 'GI', libelle: 'Génie Informatique' }, { id: 2, code: 'GD', libelle: 'Génie des données' }, { id: 3, code: 'GE', libelle: 'Génie Électrique' }],
  villes: [...new Set(offers.map((o) => o.lieu))], secteurs: [...new Set(offers.map((o) => o.entreprise.secteur))],
  salles: [{ id: 1, nom: 'Salle A101' }, { id: 2, nom: 'Amphi B' }, { id: 3, nom: 'Salle C204' }],
  etudiantsCount: 214, offresCount: 138,
});

const role = (): Role => (localStorage.getItem(ROLE_KEY) as Role) || 'ETUDIANT';

function catalogue(url: URL) {
  const q = (url.searchParams.get('q') ?? '').toLowerCase(), type = url.searchParams.get('type') ?? '';
  const ville = url.searchParams.get('ville') ?? '', entreprise = url.searchParams.get('entreprise') ?? '', competence = url.searchParams.get('competence') ?? '';
  const found = offers.filter((o) => o.statut === 'PUBLIEE')
    .filter((o) => !type || o.type === type)
    .filter((o) => !ville || o.lieu.toLowerCase().includes(ville.toLowerCase()))
    .filter((o) => !entreprise || o.entreprise.raisonSociale.toLowerCase().includes(entreprise.toLowerCase()))
    .filter((o) => !competence || o.competencesDemandees.toLowerCase().includes(competence.toLowerCase()))
    .filter((o) => !q || `${o.titre} ${o.entreprise.raisonSociale} ${o.lieu}`.toLowerCase().includes(q));
  const size = Number(url.searchParams.get('size') ?? 9), page = Number(url.searchParams.get('page') ?? 0);
  return { content: found.slice(page * size, (page + 1) * size), totalElements: found.length, totalPages: Math.max(1, Math.ceil(found.length / size)), number: page, size };
}

function dashboard() {
  return {
    filiere: { id: 1, libelle: 'Génie Informatique' }, annee: { id: 3, libelle: '2026–2027', cloturee: false },
    tauxPlacementParFiliere: [{ filiere: 'Génie Informatique', taux: 68, places: 34, etudiants: 50 }],
    totalOffres: 138, totalConventions: 96,
    offresParVille: [{ ville: 'Casablanca', count: 6 }, { ville: 'Rabat', count: 3 }, { ville: 'Khouribga', count: 2 }, { ville: 'Marrakech', count: 1 }, { ville: 'Fès', count: 1 }],
    offresParSecteur: [{ secteur: 'Services logiciels', count: 4 }, { secteur: 'Data & Cloud', count: 2 }, { secteur: 'Télécoms', count: 2 }, { secteur: 'Cybersécurité', count: 1 }],
    chargeEncadrants: [{ id: 3, enseignant: 'Adil Naciri', charge: 6 }, { id: 6, enseignant: 'Fatima Zahraoui', charge: 5 }, { id: 7, enseignant: 'Rachid Lahlou', charge: 3 }, { id: 8, enseignant: 'Samira Amrani', charge: 2 }, { id: 9, enseignant: 'Karim Bennis', charge: 1 }],
  };
}

function profile(r: Role) {
  const base = users[r];
  if (r === 'ETUDIANT') return { ...base, ...students.salma, filiereLibelle: 'Génie Informatique', anneeLibelle: '2026–2027', cvDisponible: true };
  if (r === 'ENTREPRISE') return { ...base, responsable: 'Khadija Bennis', secteur: 'Services logiciels', ville: 'Casablanca', telephone: '0522 00 11 22', siteWeb: 'www.atlas-software.ma', adresse: '12 rue Atlas, Quartier des affaires, Casablanca' };
  return { ...base, telephone: '0661 00 11 22', departement: 'Génie Informatique', specialite: r === 'ENSEIGNANT' ? 'Génie logiciel' : '' };
}

/** Resolves one request against the sample data. Unknown reads give an empty list, unknown writes succeed. */
export function demoRequest(method: string, path: string, body?: any): unknown {
  if (!store['/notifications']) seed();
  const [clean, query = ''] = path.split('?');
  const url = new URL(`http://demo${path}`);
  const r = role();
  const list = () => store[clean] ?? [];

  if (clean === '/auth/session') return localStorage.getItem(ROLE_KEY) ? users[r] : null;
  if (clean === '/auth/login') { localStorage.setItem(ROLE_KEY, body?.role ?? 'ETUDIANT'); return users[role()]; }
  if (clean === '/auth/logout') { localStorage.removeItem(ROLE_KEY); return null; }
  if (clean === '/auth/me') return profile(r);
  if (clean === '/public/referentiels') return referentiels();
  if (clean === '/notifications/non-lues') return { count: list().filter((n) => !n.lue).length };
  if (clean === '/notifications/lire-tout') { list().forEach((n) => (n.lue = true)); return null; }
  if (/^\/notifications\/\d+\/lire$/.test(clean)) { const n = list().find((x) => x.id === Number(clean.split('/')[2])); if (n) n.lue = true; return null; }
  if (clean === '/etudiant/echeances') return { maxCandidaturesActives: 5, echeances: [
    { titre: 'Dépôt du rapport d’avancement n° 2', details: 'À déposer sur la page « Mon stage »', dateEcheance: iso(15), enRetard: false },
    { titre: 'Réponse à l’invitation d’entretien', details: 'Zenith Digital · 5 janvier à 14h00', dateEcheance: iso(6), enRetard: false },
    { titre: 'Mise à jour du CV', details: 'Le CV joint aux candidatures date de plus de 6 mois', dateEcheance: iso(-4), enRetard: true },
  ] };
  if (clean === '/offres/catalogue') return catalogue(url);
  if (clean === '/coordinateur/dashboard') return dashboard();
  if (clean === '/soutenances/convention/501') return {};

  if (method === 'GET') {
    if (clean in store) return store[clean];
    if (/^\/candidatures\/\d+\/details$/.test(clean)) {
      const c = [...store['/candidatures/entreprise'], ...store['/candidatures/etudiant']].find((x) => x.id === Number(clean.split('/')[2]));
      return c ? { ...c, lettreMotivation: 'Madame, Monsieur,\n\nVotre offre correspond pleinement au projet professionnel que je construis…', message: '', cvDisponible: true } : {};
    }
    if (/\/evaluation$/.test(clean)) return clean.endsWith('501/evaluation') ? { noteGlobale: 16, mention: 'Très bien', appreciation: 'Travail rigoureux, bonne autonomie.' } : null;
    if (/rapports$/.test(clean)) return [];
    if (/avenants$/.test(clean)) return [];
    return [];
  }

  // Mutations: keep the screens coherent after an action.
  if (clean === '/candidatures/postuler') {
    const id = Number(body?.get?.('offreId'));
    store['/candidatures/etudiant'].unshift({ id: Date.now(), statut: 'SOUMISE', dateCandidature: new Date().toISOString(), offre: offers.find((o) => o.id === id) ?? offers[0], entretien: null, motifRefus: null });
    return {};
  }
  const m = clean.match(/^\/candidatures\/(\d+)\/(retirer|confirmer|examiner|accepter|refuser)$/);
  if (m) {
    const c = store['/candidatures/etudiant'].find((x) => x.id === Number(m[1]));
    if (c) c.statut = { retirer: 'RETIREE', confirmer: 'CONFIRMEE', examiner: 'EN_EXAMEN', accepter: 'ACCEPTEE', refuser: 'REFUSEE' }[m[2] as 'retirer'];
    return {};
  }
  if (/\/validation$/.test(clean)) {
    const approve = body?.approuver !== false;
    for (const key of ['/coordinateur/etudiants', '/coordinateur/entreprises']) list_key(key).forEach((x) => { if (clean.includes(`/${x.id}/`)) { x.validee = approve; x.statutValidation = approve ? 'VALIDEE' : 'REFUSEE'; x.motifRefus = approve ? null : body?.motif; } });
    store['/offres/en-attente'] = store['/offres/en-attente'].filter((o) => !clean.startsWith(`/offres/${o.id}/`) || !approve);
    store['/offres/toutes'].forEach((o) => { if (clean.startsWith(`/offres/${o.id}/`)) o.statut = approve ? 'PUBLIEE' : 'REFUSEE'; });
    store['/conventions/coordinateur'].forEach((c) => { if (clean.startsWith(`/conventions/${c.id}/`)) c.statut = approve ? 'VALIDEE' : 'REFUSEE'; });
    store['/conventions/avenants'] = store['/conventions/avenants'].filter((a) => !clean.startsWith(`/conventions/avenants/${a.id}/`));
    return {};
  }
  const enc = clean.match(/^\/conventions\/(\d+)\/encadrant\/(\d+)$/);
  if (enc) { store['/conventions/coordinateur'].forEach((c) => { if (c.id === Number(enc[1])) c.encadrant = teachers.find((t) => t.id === Number(enc[2])) ?? null; }); return {}; }
  if (clean.startsWith('/soutenances/demandes-modification/')) { store['/soutenances/demandes-modification'] = []; return {}; }
  if (/\/valider-pv$/.test(clean)) { store['/soutenances'].forEach((s) => { if (clean.includes(`/${s.id}/`)) { s.pvValide = true; s.notesVerrouillees = true; s.noteFinale = 15; s.mention = 'Très bien'; } }); return {}; }
  if (/\/note$/.test(clean)) { store['/soutenances'].forEach((s) => { if (clean.includes(`/${s.id}/`)) s.jury?.forEach((j: any) => { if (j.enseignant?.id === users[r].id) j.note = Number(body?.note); }); }); return {}; }
  if (clean === '/soutenances') return {};
  if (/\/actif$/.test(clean)) { store['/coordinateur/comptes'].forEach((c) => { if (clean.includes(`/${c.id}/`)) c.actif = clean.endsWith('true'); }); return {}; }
  if (clean === '/coordinateur/enseignants') { store['/coordinateur/enseignants'].push({ id: Date.now(), ...body, actif: true }); return {}; }
  return {};
}
function list_key(key: string) { return store[key] ?? []; }
