import { useState } from 'react';
import { Modal, Stack, Text, TextInput } from '@mantine/core';
import { useNavigate } from 'react-router-dom';
import type { Role } from '../app/auth';
import { IconChevronRight, IconSearch } from './icons';

interface Entry { q: string; where: string; to: string }

/** "I want to… → it is here", per role. Plain answers to the question "where do I find this?". */
const GUIDE: Record<Role, Entry[]> = {
  ETUDIANT: [
    { q: 'Trouver une offre de stage', where: 'Offres · recherche, filtres et favoris', to: '/offres' },
    { q: 'Mettre une offre de côté', where: 'Offres · étoile sur chaque carte, puis « Mes favoris »', to: '/offres' },
    { q: 'Postuler à une offre', where: 'Offres · ouvrez l’offre, puis « Envoyer ma candidature »', to: '/offres' },
    { q: 'Suivre mes candidatures', where: 'Candidatures · statut et étapes de chaque demande', to: '/candidatures' },
    { q: 'Confirmer un stage qui m’a été accepté', where: 'Candidatures · bouton « Confirmer le stage »', to: '/candidatures' },
    { q: 'Déposer la convention signée ou un rapport', where: 'Mon stage', to: '/stage' },
    { q: 'Voir mes dates limites et entretiens', where: 'Accueil · Échéances, ou Agenda', to: '/agenda' },
    { q: 'Changer mon CV ou mes informations', where: 'Mon profil', to: '/compte' },
  ],
  ENTREPRISE: [
    { q: 'Publier une offre', where: 'Offres · « Nouvelle offre »', to: '/' },
    { q: 'Modifier, envoyer en validation ou retirer une offre', where: 'Offres · menu ⋯ sur la carte', to: '/' },
    { q: 'Voir les candidats et planifier un entretien', where: 'Candidats · ouvrez un dossier', to: '/candidatures' },
    { q: 'Accepter ou refuser un candidat', where: 'Candidats · décision dans le dossier', to: '/candidatures' },
    { q: 'Compléter une convention', where: 'Conventions · « Compléter »', to: '/conventions' },
    { q: 'Évaluer un stagiaire, commenter ses rapports', where: 'Conventions · « Suivi »', to: '/conventions' },
    { q: 'Modifier les informations de l’entreprise', where: 'Mon profil', to: '/compte' },
  ],
  ENSEIGNANT: [
    { q: 'Voir mes stagiaires', where: 'Stagiaires', to: '/' },
    { q: 'Commenter un rapport d’avancement', where: 'Stagiaires · « Suivre le stage »', to: '/' },
    { q: 'Saisir ma note de jury', where: 'Jurys', to: '/jurys' },
    { q: 'Demander la modification d’une note verrouillée', where: 'Jurys · « Demander une modification de note »', to: '/jurys' },
    { q: 'Voir mes soutenances à venir', where: 'Agenda', to: '/agenda' },
  ],
  COORDINATEUR: [
    { q: 'Valider un compte, une offre ou une convention', where: 'Validations · onglets par catégorie', to: '/validations' },
    { q: 'Affecter un encadrant à un stagiaire', where: 'Validations · onglet « Encadrants »', to: '/validations?tab=supervisors' },
    { q: 'Traiter un avenant', where: 'Validations · onglet « Avenants »', to: '/validations?tab=amendments' },
    { q: 'Planifier une soutenance ou valider un PV', where: 'Soutenances', to: '/soutenances' },
    { q: 'Voir la charge des encadrants', where: 'Aperçu · « Charge des encadrants »', to: '/' },
    { q: 'Exporter les données ou clôturer l’année', where: 'Aperçu · bouton « Exporter »', to: '/' },
    { q: 'Ajouter un enseignant, activer un compte, changer une règle', where: 'Gestion', to: '/administration' },
  ],
};
const COMMON: Entry[] = [{ q: 'Changer de mode clair ou sombre', where: 'En bas du menu, à gauche', to: '' }];

const plain = (v: string) => v.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

export function Guide({ role, opened, onClose }: { role: Role; opened: boolean; onClose: () => void }) {
  const [text, setText] = useState('');
  const navigate = useNavigate();
  const entries = [...GUIDE[role], ...COMMON];
  const hits = entries.filter((e) => !text.trim() || plain(`${e.q} ${e.where}`).includes(plain(text.trim())));

  return (
    <Modal opened={opened} onClose={onClose} size="md" title="Où trouver ?" centered>
      <Text size="sm" c="dimmed" mb="sm">Dites ce que vous voulez faire ; on vous indique la page.</Text>
      <TextInput aria-label="Chercher dans le guide" placeholder="Ex. : rapport, entretien, encadrant…" leftSection={<IconSearch size={16} />}
        value={text} onChange={(e) => setText(e.currentTarget.value)} data-autofocus />
      <Stack gap={8} mt="md">
        {hits.map((e) => (
          <button key={e.q} type="button" className="guide-item" onClick={() => { onClose(); setText(''); if (e.to) navigate(e.to); }}>
            <div><b>{e.q}</b><span>{e.where}</span></div>
            <IconChevronRight size={18} />
          </button>
        ))}
        {!hits.length && <Text c="dimmed" ta="center" py="lg" size="sm">Rien trouvé ; essayez un autre mot.</Text>}
      </Stack>
    </Modal>
  );
}
