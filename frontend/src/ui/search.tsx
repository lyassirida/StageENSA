import { useEffect, useState } from 'react';
import { Modal, Stack, Text, TextInput } from '@mantine/core';
import { useNavigate } from 'react-router-dom';
import { api } from '../lib/api';
import { fullName } from '../lib/format';
import type { Role } from '../app/auth';
import { IconSearch } from './icons';

interface Hit { label: string; kind: string; to: string }

const q = (v: string) => encodeURIComponent(v);

/** Everything the signed-in user may look for, built from the live lists. */
async function records(role: Role): Promise<Hit[]> {
  const get = async (path: string, map: (x: any) => Hit) => {
    try {
      const data = await api.get<any>(path);
      return (data?.content ?? data ?? []).map(map) as Hit[];
    } catch { return []; }
  };
  const account = (kind: string) => (x: any) => {
    const name = x.raisonSociale || fullName(x);
    return { label: name, kind, to: `/administration?tab=accounts&q=${q(x.email)}` };
  };
  const convention = (to: string) => (c: any) => ({ label: `${fullName(c.etudiant)} · ${c.numeroUnique}`, kind: 'Convention', to });
  const sources: Record<Role, Promise<Hit[]>[]> = {
    ETUDIANT: [get('/offres/catalogue?size=100', (o) => ({ label: `${o.titre} · ${o.entreprise?.raisonSociale ?? ''}`, kind: 'Offre', to: `/offres?q=${q(o.titre)}` }))],
    ENTREPRISE: [
      get('/offres/entreprise', (o) => ({ label: o.titre, kind: 'Offre', to: '/' })),
      get('/candidatures/entreprise', (c) => ({ label: `${fullName(c.etudiant)} · ${c.offre.titre}`, kind: 'Candidat', to: `/candidatures?q=${q(fullName(c.etudiant))}` })),
      get('/conventions/entreprise', convention('/conventions')),
    ],
    ENSEIGNANT: [get('/conventions/enseignant', convention('/'))],
    COORDINATEUR: [
      get('/coordinateur/etudiants', account('Étudiant')), get('/coordinateur/entreprises', account('Entreprise')),
      get('/coordinateur/enseignants', account('Enseignant')),
    ],
  };
  return (await Promise.all(sources[role])).flat();
}

const plain = (v: string) => v.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
const ORDER = ['Page', 'Offre', 'Candidat', 'Convention', 'Étudiant', 'Entreprise', 'Enseignant'];

/** Ctrl+K: jump to any page, offer or person from anywhere. */
export function Search({ role, pages, opened, onOpen, onClose }: {
  role: Role; pages: [path: string, label: string][]; opened: boolean; onOpen: () => void; onClose: () => void;
}) {
  const [text, setText] = useState('');
  const [data, setData] = useState<Hit[]>([]);
  const [index, setIndex] = useState(0);
  const navigate = useNavigate();

  useEffect(() => {
    const key = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); opened ? onClose() : onOpen(); }
    };
    window.addEventListener('keydown', key);
    return () => window.removeEventListener('keydown', key);
  }, [opened, onOpen, onClose]);
  useEffect(() => { if (opened) { setText(''); setIndex(0); records(role).then(setData); } }, [opened, role]);

  const all: Hit[] = [...pages.map(([to, label]) => ({ label, kind: 'Page', to })), { label: 'Mon profil', kind: 'Page', to: '/compte' }, ...data];
  const hits = all.filter((h) => plain(`${h.label} ${h.kind}`).includes(plain(text.trim()))).slice(0, 10)
    .sort((a, b) => ORDER.indexOf(a.kind) - ORDER.indexOf(b.kind));
  const go = (h?: Hit) => { if (h) { onClose(); navigate(h.to); } };
  let lastKind = '';

  return (
    <Modal opened={opened} onClose={onClose} withCloseButton={false} size="lg" yOffset="10vh" centered={false} title="Rechercher dans StageENSA">
      <TextInput data-autofocus size="md" aria-label="Recherche globale" placeholder="Une page, une offre, une personne…" leftSection={<IconSearch size={18} />}
        value={text} onChange={(e) => { setText(e.currentTarget.value); setIndex(0); }}
        onKeyDown={(e) => {
          if (e.key === 'ArrowDown') { e.preventDefault(); setIndex((i) => Math.min(i + 1, hits.length - 1)); }
          if (e.key === 'ArrowUp') { e.preventDefault(); setIndex((i) => Math.max(i - 1, 0)); }
          if (e.key === 'Enter') go(hits[index]);
        }} />
      <Stack gap={2} mt="sm">
        {hits.map((h, i) => {
          const header = h.kind !== lastKind ? <div className="hit-kind">{h.kind === 'Page' ? 'Pages' : `${h.kind}s`}</div> : null;
          lastKind = h.kind;
          return (
            <div key={`${h.kind}-${h.label}-${i}`}>
              {header}
              <button type="button" className={i === index ? 'hit on' : 'hit'} onMouseEnter={() => setIndex(i)} onClick={() => go(h)}>
                <span>{h.label}</span><small>{h.kind === 'Page' ? 'Aller' : h.kind}</small>
              </button>
            </div>
          );
        })}
        {!hits.length && <Text c="dimmed" ta="center" py="lg" size="sm">Aucun résultat.</Text>}
      </Stack>
    </Modal>
  );
}
