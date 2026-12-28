import { Activity, type Stat } from '../ui/dashboard';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useNavigate } from 'react-router-dom';
import {
  ActionIcon, Alert, Avatar, Badge, Button, Card, Drawer, FileInput, Group, Pagination, Select, SimpleGrid, Stack, Stepper, Tabs, Text, TextInput,
  Textarea, ThemeIcon, Title,
} from '@mantine/core';
import { useDebouncedValue } from '@mantine/hooks';
import { IconEye, IconArrowRight, IconClock, IconMapPin, IconSearch, IconStar, IconStarFilled } from '../ui/icons';
import { api } from '../lib/api';
import { useAction, useApi } from '../lib/hooks';
import { date, dateTime, fullName, initials, TYPES, STATUS } from '../lib/format';
import { useAuth } from '../app/auth';
import { confirm, Empty, Field, Loading, Page, PdfPicker, Status } from '../ui';
import { Amendments, Reports } from '../ui/internship';

const ACTIVE = ['SOUMISE', 'EN_EXAMEN', 'ENTRETIEN'];

export function Home() {
  const { user } = useAuth();
  const { t } = useTranslation();
  const due = useApi('/etudiant/echeances');
  const apps = useApi<any[]>('/candidatures/etudiant');
  const convs = useApi<any[]>('/conventions/etudiant');
  const conv = convs.data?.[0];
  const active = apps.data?.filter((c) => ACTIVE.includes(c.statut)).length ?? 0;
  const accepted = apps.data?.find((c) => c.statut === 'ACCEPTEE');

  // How many of the four milestones are behind the student.
  const reached = conv?.statut === 'SIGNEE' ? 4 : conv ? 2 : accepted ? 2 : apps.data?.length ? 1 : 0;
  const next = accepted
    ? { title: 'Une entreprise vous a accepté', text: `Confirmez « ${accepted.offre.titre} » chez ${accepted.offre.entreprise.raisonSociale} pour lancer la convention.`, to: '/candidatures', cta: 'Confirmer ma place' }
    : conv
      ? { title: 'Votre stage', text: conv.statut === 'VALIDEE' ? 'La convention est validée : déposez la version signée.' : conv.sujet || conv.candidature?.offre?.titre, to: '/stage', cta: 'Ouvrir mon stage' }
      : { title: 'Trouvez votre stage', text: 'Parcourez les offres publiées pour votre filière et postulez avec votre CV.', to: '/offres', cta: 'Voir les offres' };

  return (
    <Page title={t('student.hello', { name: user!.prenom })} description={t('student.homeDesc')}
      stats={[
        { label: 'Candidatures en cours', value: active, hint: `sur ${due.data?.maxCandidaturesActives ?? '—'} autorisées` },
        { label: 'Candidatures envoyées', value: apps.data?.length ?? 0, hint: 'depuis le début de l\'année' },
        { label: 'Entretiens', value: apps.data?.filter((c) => c.statut === 'ENTRETIEN').length ?? 0, hint: 'à préparer' },
        { label: 'Convention', value: conv ? STATUS[conv.statut]?.[0] : 'Aucune', hint: conv?.entreprise?.raisonSociale ?? 'pas encore de stage' },
      ]}>
      {user!.validee === false && <Alert color="yellow">Votre compte attend la validation du coordinateur.</Alert>}
      <Card padding="xl">
        <div className="eyebrow">Prochaine étape</div>
        <Group justify="space-between" align="flex-end" mt={6}>
          <div style={{ maxWidth: 620 }}>
            <Title order={2} fz={{ base: 24, sm: 30 }}>{next.title}</Title>
            <Text mt={8} c="dimmed">{next.text}</Text>
          </div>
          <Button component={Link} to={next.to} size="md" rightSection={<IconArrowRight size={16} />}>{next.cta}</Button>
        </Group>
        <SimpleGrid cols={{ base: 2, sm: 4 }} mt={36} spacing="xs">
          {['Candidature', 'Acceptation', 'Convention', 'Stage'].map((label, i) => (
            <div key={label}>
              <div className="meter"><i style={{ width: i < reached ? '100%' : '0%' }} /></div>
              <Text size="sm" mt={8} fw={i === reached ? 600 : 400} c={i <= reached ? undefined : 'dimmed'}>{i + 1}. {label}</Text>
            </div>
          ))}
        </SimpleGrid>
      </Card>
      <SimpleGrid cols={{ base: 1, md: 2 }} style={{ alignItems: 'start' }}>
      <Card>
        <Title order={3} fz="md" mb="sm">Échéances</Title>
        <Loading {...due} hasData={!!due.data} retry={due.reload}>
          {!due.data?.echeances?.length ? <Empty title="Rien d'urgent" hint="Vos dates limites apparaîtront ici." /> : (
            <Stack>
              {due.data.echeances.map((e: any, i: number) => (
                <Group key={i} wrap="nowrap">
                  <ThemeIcon variant="light" color={e.enRetard ? 'red' : undefined} radius="xl"><IconClock size={16} /></ThemeIcon>
                  <div style={{ flex: 1 }}><Text size="sm" fw={600}>{e.titre}</Text><Text size="sm" c="dimmed">{e.details}</Text></div>
                  <Text size="sm" c={e.enRetard ? 'red' : 'dimmed'}>{date(e.dateEcheance)}</Text>
                </Group>
              ))}
            </Stack>
          )}
        </Loading>
      </Card>
        <Activity />
      </SimpleGrid>
    </Page>
  );
}

export function Offers() {
  const { t } = useTranslation();
  const [q, setQ] = useState(() => new URLSearchParams(window.location.search).get('q') ?? '');
  const { user } = useAuth();
  const storage = `stage-favoris-${user!.id}`;
  const [favorites, setFavorites] = useState<Record<number, any>>(() => JSON.parse(localStorage.getItem(storage) ?? '{}'));
  const [onlyFavorites, setOnlyFavorites] = useState(false);
  const toggleFavorite = (o: any) => setFavorites((current) => {
    const next = { ...current };
    if (next[o.id]) delete next[o.id]; else next[o.id] = o;
    localStorage.setItem(storage, JSON.stringify(next));
    return next;
  });
  const [ville, setVille] = useState('');
  const [entreprise, setEntreprise] = useState('');
  const [competence, setCompetence] = useState('');
  const [type, setType] = useState<string | null>(null);
  const [page, setPage] = useState(1);
  const [open, setOpen] = useState<any>(null);
  const [filters] = useDebouncedValue({ q, ville, entreprise, competence }, 300);
  const params = new URLSearchParams({ page: String(page - 1), size: '9' });
  Object.entries({ ...filters, type: type ?? '' }).forEach(([k, v]) => v.trim() && params.set(k, v.trim()));
  const list = useApi(`/offres/catalogue?${params}`);
  const offers: any[] = onlyFavorites ? Object.values(favorites) : list.data?.content ?? [];
  const change = (set: (v: string) => void) => (e: { currentTarget: { value: string } }) => { set(e.currentTarget.value); setPage(1); };

  return (
    <Page title={t('student.offersTitle')} description={t('student.offersDesc')}
      actions={<Button variant={onlyFavorites ? 'filled' : 'default'} leftSection={<IconStar size={16} />} onClick={() => setOnlyFavorites((v) => !v)}>
        Mes favoris ({Object.keys(favorites).length})
      </Button>}
      stats={[
        { label: 'Offres ouvertes', value: list.data?.totalElements ?? offers.length, hint: 'pour votre filière' },
        { label: 'Entreprises', value: new Set(offers.map((o) => o.entreprise?.id)).size, hint: 'sur cette page' },
        { label: 'Villes', value: new Set(offers.map((o) => o.lieu)).size, hint: 'sur cette page' },
        { label: 'Places', value: offers.reduce((n, o) => n + (o.nombrePlaces ?? 0), 0), hint: 'sur cette page' },
      ]}>
      <SimpleGrid cols={{ base: 1, sm: 2, md: 5 }}>
        <TextInput aria-label="Rechercher" placeholder="Rechercher" leftSection={<IconSearch size={16} />} value={q} onChange={change(setQ)} />
        <Select aria-label="Type" placeholder="Tous les types" clearable value={type} onChange={(v) => { setType(v); setPage(1); }}
          data={Object.entries(TYPES).map(([value, label]) => ({ value, label }))} />
        <TextInput aria-label="Ville" placeholder="Ville" value={ville} onChange={change(setVille)} />
        <TextInput aria-label="Entreprise" placeholder="Entreprise" value={entreprise} onChange={change(setEntreprise)} />
        <TextInput aria-label="Compétence" placeholder="Compétence" value={competence} onChange={change(setCompetence)} />
      </SimpleGrid>
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        {offers.length === 0 ? <Card><Empty title="Aucune offre ne correspond" hint="Essayez d'élargir vos filtres." /></Card> : (
          <SimpleGrid cols={{ base: 1, sm: 2, lg: 3 }} className="stagger">
            {offers.map((o) => (
              <div key={o.id} className="fav">
              <Card component="button" type="button" className="clickable lift" ta="left" onClick={() => setOpen(o)}>
                <Group justify="space-between" mb="lg" wrap="nowrap">
                  <Avatar radius={16} size={48} style={{ background: 'var(--avatar-bg)', color: 'var(--avatar-ink)', fontWeight: 700 }}>{initials(o.entreprise?.raisonSociale ?? '?')}</Avatar>
                  <Badge variant="light">{TYPES[o.type]}</Badge>
                </Group>
                <Text fw={600} fz="lg" lh={1.3} ff="heading">{o.titre}</Text>
                <Text size="sm" c="dimmed" mt={6}>{o.entreprise?.raisonSociale}</Text>
                <Group justify="space-between" mt="auto" pt="lg">
                  <Group gap={4}><IconMapPin size={14} opacity={0.6} /><Text size="sm">{o.lieu}</Text></Group>
                  <Text size="sm" c="dimmed">{o.dureeMois} mois</Text>
                </Group>
                {o.dateLimite && <Deadline value={o.dateLimite} />}
              </Card>
              <ActionIcon className="fav-btn" variant="subtle" color={favorites[o.id] ? 'yellow' : 'gray'} aria-pressed={!!favorites[o.id]}
                aria-label={favorites[o.id] ? 'Retirer des favoris' : 'Ajouter aux favoris'} onClick={() => toggleFavorite(o)}>
                {favorites[o.id] ? <IconStarFilled size={18} /> : <IconStar size={18} />}
              </ActionIcon>
              </div>
            ))}
          </SimpleGrid>
        )}
        {!onlyFavorites && list.data?.totalPages > 1 && <Group justify="center"><Pagination total={list.data.totalPages} value={page} onChange={setPage} /></Group>}
      </Loading>
      <Drawer opened={!!open} onClose={() => setOpen(null)} title={open?.entreprise?.raisonSociale}>
        {open && <Offer offer={open} onApplied={() => setOpen(null)} />}
      </Drawer>
    </Page>
  );
}

function Deadline({ value }: { value: string }) {
  const days = Math.ceil((new Date(value).getTime() - Date.now()) / 864e5);
  return <Text size="xs" mt={8} c={days <= 7 ? 'orange' : 'dimmed'}>{days < 0 ? 'Candidatures closes' : days === 0 ? "Dernier jour pour candidater" : `Encore ${days} jour${days > 1 ? 's' : ''} pour candidater`}</Text>;
}

function Offer({ offer, onApplied }: { offer: any; onApplied: () => void }) {
  const [letter, setLetter] = useState('');
  const [message, setMessage] = useState('');
  const [cv, setCv] = useState<File | null>(null);
  const { busy, run } = useAction();
  const navigate = useNavigate();

  return (
    <Stack>
      <Title order={2} fz={22}>{offer.titre}</Title>
      <SimpleGrid cols={2}>
        <Field label="Type">{TYPES[offer.type]}</Field>
        <Field label="Lieu">{offer.lieu}</Field>
        <Field label="Période">{date(offer.dateDebut)} → {date(offer.dateFin)}</Field>
        <Field label="Postes">{offer.nombrePlaces}</Field>
        <Field label="Candidater avant le">{date(offer.dateLimite)}</Field>
        <Field label="Secteur">{offer.entreprise?.secteur}</Field>
      </SimpleGrid>
      <Field label="Description">{offer.description}</Field>
      {offer.descriptionComplementaire && <Field label="Compléments">{offer.descriptionComplementaire}</Field>}
      <Field label="Compétences demandées">{offer.competencesDemandees}</Field>
      <Title order={3} fz="md" mt="md">Postuler</Title>
      <Textarea label="Lettre de motivation" autosize minRows={4} value={letter} onChange={(e) => setLetter(e.currentTarget.value)} />
      <TextInput label="Message à l'entreprise" value={message} onChange={(e) => setMessage(e.currentTarget.value)} />
      <FileInput label="CV pour cette candidature (PDF)" placeholder="Par défaut : le CV de votre compte" accept="application/pdf" clearable value={cv} onChange={setCv} />
      <Button loading={busy} onClick={async () => {
        const d = new FormData();
        d.append('offreId', String(offer.id)); d.append('lettreMotivation', letter); d.append('message', message);
        if (cv) d.append('cv', cv);
        if (await run(() => api.post('/candidatures/postuler', d), 'Candidature envoyée.')) { onApplied(); navigate('/candidatures'); }
      }}>Envoyer ma candidature</Button>
    </Stack>
  );
}

export function Applications() {
  const { t } = useTranslation();
  const list = useApi<any[]>('/candidatures/etudiant');
  const [tab, setTab] = useState('all');
  const { busy, run } = useAction();
  const items = (list.data ?? []).filter((c) => tab === 'all' || (tab === 'active') === [...ACTIVE, 'ACCEPTEE'].includes(c.statut));
  const act = async (path: string, ok: string) => { if (await run(() => api.post(path), ok)) list.reload(); };

  return (
    <Page title={t('student.applicationsTitle')} description="Le parcours de chacune de vos demandes."
      stats={[
        { label: 'Envoyées', value: list.data?.length },
        { label: 'En cours', value: list.data?.filter((c) => ACTIVE.includes(c.statut)).length },
        { label: 'Entretiens', value: list.data?.filter((c) => c.statut === 'ENTRETIEN').length },
        { label: 'Acceptées', value: list.data?.filter((c) => ['ACCEPTEE', 'CONFIRMEE'].includes(c.statut)).length },
      ]}>
      <Tabs value={tab} onChange={(v) => setTab(v!)}>
        <Tabs.List>
          <Tabs.Tab value="all">Toutes</Tabs.Tab><Tabs.Tab value="active">En cours</Tabs.Tab><Tabs.Tab value="closed">Terminées</Tabs.Tab>
        </Tabs.List>
      </Tabs>
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        <Stack gap="md" className="stagger">
        {items.length === 0 ? <Card><Empty title="Aucune candidature ici" action={<Button component={Link} to="/offres" variant="light" mt="sm">Voir les offres</Button>} /></Card> : items.map((c) => (
          <Card key={c.id}>
            <Group justify="space-between" align="flex-start" wrap="nowrap">
              <div>
                <Text fw={650}>{c.offre.titre}</Text>
                <Text size="sm" c="dimmed">{c.offre.entreprise.raisonSociale} · {c.offre.entreprise.ville} · envoyée le {date(c.dateCandidature)}</Text>
              </div>
              <Status value={c.statut} />
            </Group>
            <div className="track">
              {['Envoyée', 'Examen', 'Entretien', 'Acceptée', 'Confirmée'].map((label, i) => {
                const at = ['SOUMISE', 'EN_EXAMEN', 'ENTRETIEN', 'ACCEPTEE', 'CONFIRMEE'].indexOf(c.statut);
                return <div key={label} className={i <= at ? 'on' : ''}><i /><span>{label}</span></div>;
              })}
            </div>
            {c.entretien && c.statut === 'ENTRETIEN' && (
              <Alert mt="md" color="grape" title={`Entretien le ${dateTime(c.entretien.dateHeure)}`}>
                {c.entretien.lieuOuLien}{c.entretien.notes ? ` · ${c.entretien.notes}` : ''}
              </Alert>
            )}
            {c.motifRefus && <Text size="sm" mt="sm" c="red">Motif : {c.motifRefus}</Text>}
            {[...ACTIVE, 'ACCEPTEE'].includes(c.statut) && (
              <Group mt="md" justify="flex-end">
                <Button variant="subtle" color="red" disabled={busy}
                  onClick={() => confirm('Retirer la candidature', 'Cette action est définitive.', () => act(`/candidatures/${c.id}/retirer`, 'Candidature retirée.'), true)}>Retirer</Button>
                {c.statut === 'ACCEPTEE' && (
                  <Button disabled={busy} onClick={() => confirm('Confirmer ce stage', 'La convention sera créée et vos autres candidatures seront annulées.', () => act(`/candidatures/${c.id}/confirmer`, 'Stage confirmé.'))}>Confirmer le stage</Button>
                )}
              </Group>
            )}
          </Card>
        ))}
        </Stack>
      </Loading>
    </Page>
  );
}

const STEP: Record<string, number> = { BROUILLON: 0, REFUSEE: 0, A_VALIDER: 1, VALIDEE: 2, SIGNEE: 4 };

export function Internship() {
  const { t } = useTranslation();
  const list = useApi<any[]>('/conventions/etudiant');
  const c = list.data?.[0];
  const soutenance = useApi(c ? `/soutenances/convention/${c.id}` : null);
  const evaluation = useApi(c ? `/suivi/conventions/${c.id}/evaluation` : null);
  const { busy, run } = useAction();
  const s = soutenance.data?.id ? soutenance.data : null;
  const ev = evaluation.data;

  return (
    <Page title={t('student.myStageTitle')} description="Convention, rapports et soutenance au même endroit.">
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        {!c ? (
          <Card><Empty title="Pas encore de convention" hint="Elle est créée dès que vous confirmez un stage accepté." action={<Button component={Link} to="/candidatures" variant="light" mt="sm">Mes candidatures</Button>} /></Card>
        ) : (
          <>
            <Card>
              <Group justify="space-between" mb="lg">
                <div><Text fw={650}>{c.sujet || c.candidature?.offre?.titre}</Text><Text size="sm" c="dimmed">{c.entreprise.raisonSociale} · {c.numeroUnique}</Text></div>
                <Status value={c.statut} />
              </Group>
              <Stepper active={STEP[c.statut] ?? 0} size="sm">
                <Stepper.Step label="Préparation" description="Par l'entreprise" />
                <Stepper.Step label="Validation" description="Coordinateur" />
                <Stepper.Step label="Signature" description="Vous" />
                <Stepper.Step label="Stage" description="Suivi" />
              </Stepper>
              {c.motifRefus && <Alert color="red" mt="md" title="Convention refusée">{c.motifRefus}</Alert>}
              <SimpleGrid cols={{ base: 1, sm: 3 }} mt="lg">
                <Field label="Période">{date(c.dateDebut)} → {date(c.dateFin)}</Field>
                <Field label="Tuteur">{c.tuteurEntreprise}</Field>
                <Field label="Encadrant">{c.encadrant ? fullName(c.encadrant) : 'Pas encore affecté'}</Field>
              </SimpleGrid>
              <Group mt="lg">
                {c.pdfDisponible && <Button variant="default" leftSection={<IconEye size={16} />} onClick={() => run(() => api.download(`/conventions/${c.id}/pdf`, `convention-${c.numeroUnique}.pdf`))}>Convention PDF</Button>}
                {c.signedPdfDisponible && <Button variant="default" leftSection={<IconEye size={16} />} onClick={() => run(() => api.download(`/conventions/${c.id}/pdf-signe`, `convention-signee-${c.numeroUnique}.pdf`))}>Version signée</Button>}
                {!c.signedPdfDisponible && <Text size="sm" c="dimmed">Aucune convention signée pour le moment.</Text>}
                {c.statut === 'VALIDEE' && <PdfPicker label="Déposer la convention signée" loading={busy} onPick={async (file) => {
                  const d = new FormData(); d.append('file', file);
                  if (await run(() => api.post(`/conventions/${c.id}/signer`, d), 'Convention déposée.')) list.reload();
                }} />}
              </Group>
            </Card>
            {(s || ev) && (
              <SimpleGrid cols={{ base: 1, md: 2 }}>
                {s && <Card>
                  <Title order={3} fz="md" mb="sm">Soutenance</Title>
                  <SimpleGrid cols={2}>
                    <Field label="Date">{date(s.dateSoutenance)} à {s.heureDebut?.slice(0, 5)}</Field>
                    <Field label="Salle">{s.salle?.nom}</Field>
                    <Field label="Jury">{s.jury?.map((j: any) => fullName(j.enseignant)).join('\n')}</Field>
                    <Field label="Résultat">{s.pvValide ? (s.noteFinale != null ? `${s.noteFinale}/20${s.mention ? ` · ${s.mention}` : ''}` : "En attente de l'évaluation du tuteur entreprise") : 'En attente du PV'}</Field>
                  </SimpleGrid>
                  {s.pvValide && <Button mt="md" variant="default" onClick={() => run(() => api.download(`/soutenances/${s.id}/pv-pdf`, 'proces-verbal.pdf'))}>Procès-verbal</Button>}
                </Card>}
                {ev && <Card>
                  <Title order={3} fz="md" mb="sm">Évaluation du tuteur</Title>
                  <Text fz={30} fw={650}>{ev.noteGlobale}/20</Text>
                  {ev.mention && <Badge>{ev.mention}</Badge>}
                  <Text size="sm" mt="sm">{ev.appreciation}</Text>
                </Card>}
              </SimpleGrid>
            )}
            {c.statut === 'SIGNEE' && <><Amendments conventionId={c.id} /><Reports conventionId={c.id} mode="student" start={c.dateDebut} end={c.dateFin} /></>}
          </>
        )}
      </Loading>
    </Page>
  );
}
