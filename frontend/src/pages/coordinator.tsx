import { Activity } from '../ui/dashboard';
import { useState, type CSSProperties } from 'react';
import { useTranslation } from 'react-i18next';
import { Link } from 'react-router-dom';
import {
  Avatar, Badge, Button, Card, Group, Menu, Modal, PasswordInput, Select, SimpleGrid, Stack, Switch, Table, Tabs, Text,
  TextInput, Title,
} from '@mantine/core';
import { DateInput, TimeInput } from '@mantine/dates';
import { useForm } from '@mantine/form';
import { IconEye, IconBriefcase, IconBuilding, IconDownload, IconFileCheck, IconPlus, IconSchool, IconChecks } from '../ui/icons';
import dayjs from 'dayjs';
import { api, saveFile } from '../lib/api';
import { useAction, useApi } from '../lib/hooks';
import { date, dateTime, fullName, initials, JURY, JURY_COLORS, ROLES, TYPES } from '../lib/format';
import { CountUp, Gauge } from '../ui/fx';
import { askReason, confirm, DataTable, Empty, Field, Loading, Page, Person, Status } from '../ui';

/** Everything waiting for the coordinator, loaded once per screen. */
function usePending() {
  const students = useApi<any[]>('/coordinateur/etudiants');
  const companies = useApi<any[]>('/coordinateur/entreprises');
  const offers = useApi<any[]>('/offres/en-attente');
  const conventions = useApi<any[]>('/conventions/coordinateur');
  const amendments = useApi<any[]>('/conventions/avenants');
  const all = [students, companies, offers, conventions, amendments];
  return {
    all, students, companies, offers, conventions, amendments,
    lists: {
      students: (students.data ?? []).filter((s) => !s.validee && s.statutValidation === 'EN_ATTENTE'),
      companies: (companies.data ?? []).filter((c) => !c.validee && !c.motifRefus),
      offers: offers.data ?? [],
      conventions: (conventions.data ?? []).filter((c) => c.statut === 'A_VALIDER'),
      supervisors: (conventions.data ?? []).filter((c) => ['VALIDEE', 'SIGNEE'].includes(c.statut) && !c.encadrant),
      amendments: (amendments.data ?? []).filter((a) => a.statut === 'EN_ATTENTE'),
    },
  };
}

const PALETTE = ['#5b9bd5', '#2fbfa5', '#e0a83e', '#9b7ede', '#e06c8a', '#7fb069'];

export function Overview() {
  const { t } = useTranslation();
  const [year, setYear] = useState<string | null>(null);
  const dash = useApi(`/coordinateur/dashboard${year ? `?anneeId=${year}` : ''}`);
  const refs = useApi('/public/referentiels');
  const pending = usePending();
  const { run } = useAction();
  const d = dash.data;
  const place = d?.tauxPlacementParFiliere?.[0];
  const suffix = year ? `?anneeId=${year}` : '';
  const todo = [
    ['Étudiants à valider', pending.lists.students.length, 'students', IconSchool, '#5b9bd5'],
    ['Entreprises à valider', pending.lists.companies.length, 'companies', IconBuilding, '#2fbfa5'],
    ['Offres à publier', pending.lists.offers.length, 'offers', IconBriefcase, '#e0a83e'],
    ['Conventions à valider', pending.lists.conventions.length, 'conventions', IconFileCheck, '#9b7ede'],
    ['Stagiaires sans encadrant', pending.lists.supervisors.length, 'supervisors', IconSchool, '#e06c8a'],
    ['Avenants à traiter', pending.lists.amendments.length, 'amendments', IconFileCheck, '#7fb069'],
  ] as const;
  const file = (path: string, name: string) => run(() => api.download(`/coordinateur/exports/${path}${suffix}`, name));

  return (
    <Page title={t('coordinator.overviewTitle')} description={d && `${d.filiere.libelle} · ${d.annee.libelle}`}
      actions={<>
        <Select aria-label="Année universitaire" w={160} allowDeselect={false} value={year ?? (d ? String(d.annee.id) : null)} onChange={setYear}
          data={(refs.data?.annees ?? []).map((a: any) => ({ value: String(a.id), label: a.libelle }))} />
        <Menu position="bottom-end" width={240}>
          <Menu.Target><Button variant="default" leftSection={<IconDownload size={16} />}>Exporter</Button></Menu.Target>
          <Menu.Dropdown>
            <Menu.Item onClick={() => file('etudiants-sans-stage.csv', 'etudiants-sans-stage.csv')}>Étudiants sans stage (CSV)</Menu.Item>
            <Menu.Item onClick={() => file('conventions.xlsx', 'conventions.xlsx')}>Conventions (Excel)</Menu.Item>
            <Menu.Item onClick={() => file('soutenances.xlsx', 'soutenances.xlsx')}>Soutenances (Excel)</Menu.Item>
            {d && !d.annee.cloturee && <>
              <Menu.Divider />
              <Menu.Item color="red" onClick={() => confirm("Clôturer l'année", `L'année ${d.annee.libelle} passera en lecture seule. Cette action est définitive.`, async () => {
                if (await run(() => api.post(`/coordinateur/annees/${d.annee.id}/cloturer`), 'Année clôturée.')) { dash.reload(); refs.reload(); }
              }, true)}>Clôturer l'année</Menu.Item>
            </>}
          </Menu.Dropdown>
        </Menu>
      </>}>
      <Loading {...dash} hasData={!!d} retry={dash.reload}>
        {d && <Stack gap="xl">
          <SimpleGrid cols={{ base: 1, md: 2 }} spacing="xl">
            <Card padding="xl" className="dash-card">
              <div className="eyebrow">Taux de placement</div>
              <div style={{ '--a': '#2fbfa5' } as CSSProperties}><Gauge value={place?.taux ?? 0}>
                <Text fz={54} fw={700} lh={1} className="tnum" ff="heading"><CountUp value={Math.round(place?.taux ?? 0)} suffix="%" /></Text>
              </Gauge></div>
              <Group mt="xl" justify="space-around" style={{ borderTop: '1px solid var(--line-strong)', paddingTop: 18 }}>
                {([['Placés', '#2fbfa5', <><CountUp value={place?.places ?? 0} /> / {place?.etudiants ?? 0}</>], ['Offres', '#5b9bd5', <CountUp value={d.totalOffres} />], ['Conventions', '#9b7ede', <CountUp value={d.totalConventions} />]] as const).map(([label, hex, v]) => (
                  <div key={label}><Text fz={26} fw={600} className="tnum" ff="heading" style={{ color: hex }}>{v}</Text><Text size="sm" c="dimmed">{label}</Text></div>
                ))}
              </Group>
            </Card>
            <SimpleGrid cols={2} spacing="xl" className="stagger">
              {todo.map(([label, n, tab, Icon, hex]) => (
                <Card key={label} component={Link} to={`/validations?tab=${tab}`} className="lift dash-card stripe" padding="md" style={{ '--s': hex, opacity: n ? 1 : 0.55 } as CSSProperties}>
                  <Group justify="space-between" wrap="nowrap">
                    <Text fz={32} fw={650} lh={1} className="tnum" ff="heading" style={{ color: n ? hex : undefined }}><CountUp value={n} /></Text>
                    <span className="todo-ico" style={{ '--s': hex } as CSSProperties}><Icon size={17} /></span>
                  </Group>
                  <Text size="sm" mt="sm" c="dimmed">{label}</Text>
                </Card>
              ))}
            </SimpleGrid>
          </SimpleGrid>
          <div>
            <div className="group-head"><span className="gbar" style={{ background: '#5b9bd5' }} />Répartition des offres<span className="cnt">{d.totalOffres} offres</span></div>
          <SimpleGrid cols={{ base: 1, md: 2 }} spacing="xl">
            {[['Offres par ville', d.offresParVille, 'ville'], ['Offres par secteur', d.offresParSecteur, 'secteur']].map(([title, data, key]: any) => {
              const max = Math.max(1, ...data.map((x: any) => x.count));
              return (
                <Card key={title} className="dash-card">
                  <Title order={3} fz="md" mb="lg">{title}</Title>
                  {data.length === 0 ? <Empty title="Pas encore de données" /> : (
                    <Stack gap="md">
                      {data.map((x: any, i: number) => (
                        <div key={x[key]}>
                          <Group justify="space-between" mb={6}><Text size="sm">{x[key]}</Text><Text size="sm" fw={700} className="tnum" style={{ color: PALETTE[i % PALETTE.length] }}>{x.count}</Text></Group>
                          <div className="meter"><i style={{ width: `${(x.count / max) * 100}%`, background: PALETTE[i % PALETTE.length] }} /></div>
                        </div>
                      ))}
                    </Stack>
                  )}
                </Card>
              );
            })}
          </SimpleGrid>
          </div>
          <TeacherLoad teachers={d.chargeEncadrants} />
        </Stack>}
      </Loading>
      <Activity />
    </Page>
  );
}

const LOAD_PREVIEW = 6;

/** Supervisor workload: the busiest first, the rest behind "Voir tout" or the search. */
function TeacherLoad({ teachers }: { teachers: any[] }) {
  const [query, setQuery] = useState('');
  const [all, setAll] = useState(false);
  const plain = (v: string) => v.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
  const q = plain(query);
  const found = [...teachers].sort((a, b) => b.charge - a.charge).filter(e => plain(e.enseignant).includes(q));
  const shown = all || q ? found : found.slice(0, LOAD_PREVIEW);
  return (
    <div>
      <Group justify="space-between" mb="md">
        <Group gap="sm" wrap="nowrap"><span className="gbar" style={{ background: '#9b7ede' }} /><Title order={3} fz="md">Charge des encadrants</Title></Group>
        <TextInput aria-label="Rechercher un encadrant" placeholder="Rechercher un encadrant" w={{ base: '100%', xs: 280 }}
          value={query} onChange={e => setQuery(e.currentTarget.value)} />
      </Group>
      {shown.length === 0 ? <Empty title="Aucun encadrant trouvé" /> : (
        <SimpleGrid cols={{ base: 1, xs: 2, lg: 3 }}>
          {shown.map(e => (
            <Card key={e.id} padding="md" className="dash-card">
              <Person name={e.enseignant} sub={`${e.charge} étudiant(s) sur 8`} />
              <div className="dots" style={{ marginTop: 14 }}>{Array.from({ length: 8 }, (_, i) => <i key={i} className={i < e.charge ? 'on' : ''} />)}</div>
            </Card>
          ))}
        </SimpleGrid>
      )}
      {!q && teachers.length > LOAD_PREVIEW && (
        <Group justify="center" mt="md">
          <Button variant="default" onClick={() => setAll(v => !v)}>{all ? 'Voir moins' : `Voir tout (${teachers.length})`}</Button>
        </Group>
      )}
    </div>
  );
}

function Decision({ approve, reject, busy, label = 'Approuver' }: { approve: () => void; reject: (motif: string) => void; busy: boolean; label?: string }) {
  return (
    <Group gap="xs" justify="flex-end" wrap="nowrap">
      <Button size="xs" variant="subtle" color="red" disabled={busy} onClick={() => askReason('Refuser', reject)}>Refuser</Button>
      <Button size="xs" variant="light" disabled={busy} onClick={approve}>{label}</Button>
    </Group>
  );
}

export function Validations() {
  const { t } = useTranslation();
  const p = usePending();
  const teachers = useApi<any[]>('/coordinateur/enseignants');
  const allOffers = useApi<any[]>('/offres/toutes');
  const [offerQuery, setOfferQuery] = useState('');
  const [offerStatus, setOfferStatus] = useState<string | null>(null);
  const [tab, setTab] = useState(() => new URLSearchParams(window.location.search).get('tab') ?? 'students');
  const [open, setOpen] = useState<any>(null);
  const { busy, run } = useAction();
  const decide = async (path: string, approuver: boolean, motif: string | null, reload: () => void) => {
    if (await run(() => api.post(path, { approuver, motif }), approuver ? 'Approuvé.' : 'Refusé.')) { reload(); allOffers.reload(); setOpen(null); }
  };
  const buttons = (path: string, reload: () => void) => (
    <Decision busy={busy} approve={() => decide(path, true, null, reload)} reject={(m) => decide(path, false, m, reload)} />
  );
  const l = p.lists;
  const filteredOffers = (allOffers.data ?? []).filter((o) => {
    if (offerStatus && o.statut !== offerStatus) return false;
    const q = offerQuery.trim().toLowerCase();
    if (!q) return true;
    return [o.titre, o.entreprise?.raisonSociale, o.lieu, o.type].filter(Boolean).some((x) => String(x).toLowerCase().includes(q));
  });
  const tabs = [['students', 'Étudiants'], ['companies', 'Entreprises'], ['offers', 'Offres'], ['allOffers', 'Toutes les offres'], ['conventions', 'Conventions'], ['supervisors', 'Encadrants'], ['amendments', 'Avenants']] as const;
  const empty = <Empty title="Tout est à jour" hint="Aucun élément en attente dans cette catégorie." />;
  const loading = p.all.some((x) => x.loading);

  return (
    <Page title={t('coordinator.validationsTitle')} description={t('coordinator.validationsDesc')}
      stats={[
        { label: 'Étudiants', value: l.students.length, hint: 'comptes à valider' },
        { label: 'Entreprises', value: l.companies.length, hint: 'comptes à valider' },
        { label: 'Offres et conventions', value: l.offers.length + l.conventions.length, hint: 'à examiner' },
        { label: 'Encadrement', value: l.supervisors.length + l.amendments.length, hint: 'affectations et avenants' },
      ]}>
      <Tabs value={tab} onChange={(v) => setTab(v!)}>
        <Tabs.List>
          {tabs.map(([k, label]) => {
            const count = k === 'allOffers' ? 0 : l[k].length;
            return <Tabs.Tab key={k} value={k} rightSection={count ? <Badge size="sm" circle={count < 10}>{count}</Badge> : null}>{label}</Tabs.Tab>;
          })}
        </Tabs.List>
      </Tabs>
      {tab === 'allOffers' && (
        <Loading {...allOffers} hasData={!!allOffers.data} retry={allOffers.reload}>
          <Group>
            <TextInput aria-label="Rechercher une offre" placeholder="Rechercher titre, entreprise, lieu..." value={offerQuery} onChange={(e) => setOfferQuery(e.currentTarget.value)} style={{ flex: 1, minWidth: 220 }} />
            <Select aria-label="Statut" placeholder="Tous les statuts" clearable w={190} value={offerStatus} onChange={setOfferStatus}
              data={(['BROUILLON', 'EN_ATTENTE', 'PUBLIEE', 'REFUSEE', 'CLOTUREE'] as const).map((value) => ({ value, label: value.replace(/_/g, ' ') }))} />
          </Group>
          <DataTable head={['Offre', 'Entreprise', 'Type', 'Lieu', 'Date limite', 'Statut', '']} empty={<Empty title="Aucune offre trouvée" />} rows={filteredOffers.map((o) => (
            <Table.Tr key={o.id}>
              <Table.Td><Text size="sm" fw={600}>{o.titre}</Text></Table.Td>
              <Table.Td><Text size="sm">{o.entreprise?.raisonSociale ?? '—'}</Text></Table.Td>
              <Table.Td><Badge variant="light">{TYPES[o.type] ?? o.type}</Badge></Table.Td>
              <Table.Td><Text size="sm">{o.lieu ?? '—'}</Text></Table.Td>
              <Table.Td><Text size="sm">{date(o.dateLimite)}</Text></Table.Td>
              <Table.Td><Status value={o.statut} /></Table.Td>
              <Table.Td ta="right"><Button size="compact-sm" variant="subtle" onClick={() => setOpen(o)}>Détail</Button></Table.Td>
            </Table.Tr>
          ))} />
        </Loading>
      )}
      {tab !== 'allOffers' && <Loading loading={loading} hasData={p.all.every((x) => x.data)} error={p.all.find((x) => x.error)?.error} retry={() => p.all.forEach((x) => x.reload())}>
        {['students', 'companies', 'offers', 'conventions'].includes(tab) && (() => {
          const requests = tab === 'students' ? l.students.map((s) => ({ id: s.id, name: fullName(s), sub: s.email, facts: [['Numéro', s.numeroEtudiant], ['Année', s.anneeEtude]], path: `/coordinateur/etudiants/${s.id}/validation`, reload: p.students.reload }))
            : tab === 'companies' ? l.companies.map((c) => ({ id: c.id, name: c.raisonSociale, sub: c.email, facts: [['Secteur', c.secteur], ['Ville', c.ville], ['Responsable', c.responsable], ['Téléphone', c.telephone]], path: `/coordinateur/entreprises/${c.id}/validation`, reload: p.companies.reload }))
            : tab === 'offers' ? l.offers.map((o) => ({ id: o.id, name: o.titre, sub: o.entreprise?.raisonSociale, facts: [['Type', TYPES[o.type]], ['Lieu', o.lieu]], path: `/offres/${o.id}/validation`, reload: p.offers.reload, read: o }))
            : l.conventions.map((c) => ({ id: c.id, name: fullName(c.etudiant), sub: c.entreprise.raisonSociale, facts: [['Sujet', c.sujet], ['Numéro', c.numeroUnique]], path: `/conventions/${c.id}/validation`, reload: p.conventions.reload, read: { ...c, titre: c.sujet, description: c.missions } }));
          if (!requests.length) return <Card>{empty}</Card>;
          const approveAll = () => confirm('Tout approuver', `${requests.length} comptes seront validés.`, async () => {
            await run(async () => { for (const r of requests) await api.post(r.path, { approuver: true, motif: null }); }, 'Comptes approuvés.');
            requests[0].reload();
          });
          return (
            <>
            {['students', 'companies'].includes(tab) && requests.length > 1 && (
              <Group justify="flex-end"><Button leftSection={<IconChecks size={16} />} loading={busy} onClick={approveAll}>Tout approuver ({requests.length})</Button></Group>
            )}
            <SimpleGrid cols={{ base: 1, sm: 2, lg: 3 }} className="stagger">
              {requests.map((r: any) => (
                <Card key={`${tab}-${r.id}`} className="lift">
                  <Person name={r.name} sub={r.sub} />
                  <SimpleGrid cols={2} mt="md" mb="md">{r.facts.map(([k, v]: any) => <Field key={k} label={k}>{v}</Field>)}</SimpleGrid>
                  {r.read && <Button size="compact-sm" variant="subtle" mb="sm" style={{ alignSelf: 'flex-start' }} onClick={() => setOpen(r.read)}>Lire le détail</Button>}
                  <div style={{ marginTop: 'auto' }}>{buttons(r.path, r.reload)}</div>
                </Card>
              ))}
            </SimpleGrid>
            </>
          );
        })()}
        {tab === 'supervisors' && <DataTable head={['Étudiant', 'Sujet', 'Encadrant à affecter']} empty={empty} rows={l.supervisors.map((c) => (
          <Table.Tr key={c.id}>
            <Table.Td><Person name={fullName(c.etudiant)} sub={c.entreprise.raisonSociale} /></Table.Td>
            <Table.Td><Text size="sm">{c.sujet}</Text></Table.Td>
            <Table.Td><Select aria-label="Encadrant" placeholder="Choisir un enseignant" searchable disabled={busy} data={(teachers.data ?? []).filter((t) => t.actif).map((t) => ({ value: String(t.id), label: fullName(t) }))}
              onChange={async (id) => { if (id && await run(() => api.post(`/conventions/${c.id}/encadrant/${id}`), 'Encadrant affecté.')) p.conventions.reload(); }} /></Table.Td>
          </Table.Tr>
        ))} />}
        {tab === 'amendments' && <DataTable head={['Étudiant', 'Modification demandée', 'Date', '']} empty={empty} rows={l.amendments.map((a) => (
          <Table.Tr key={a.id}>
            <Table.Td><Person name={a.etudiantNom} sub={a.entrepriseNom} /></Table.Td><Table.Td><Text size="sm">{a.objetModification}</Text></Table.Td><Table.Td>{date(a.dateDemande)}</Table.Td>
            <Table.Td>{buttons(`/conventions/avenants/${a.id}/validation`, p.amendments.reload)}</Table.Td>
          </Table.Tr>
        ))} />}
      </Loading>}
      <Modal opened={!!open} onClose={() => setOpen(null)} title={open?.titre} size="lg">
        {open && <Stack>
          <Field label="Contenu">{open.description}</Field>
          {open.competencesDemandees && <Field label="Compétences">{open.competencesDemandees}</Field>}
          <SimpleGrid cols={2}><Field label="Début">{date(open.dateDebut)}</Field><Field label="Fin">{date(open.dateFin)}</Field></SimpleGrid>
          {open.tuteurEntreprise && <Field label="Tuteur">{`${open.tuteurEntreprise} · ${open.tuteurEmail ?? ''}`}</Field>}
        </Stack>}
      </Modal>
    </Page>
  );
}

function PlanForm({ defenses, onSaved }: { defenses: any[]; onSaved: () => void }) {
  const conventions = useApi<any[]>('/conventions/coordinateur');
  const teachers = useApi<any[]>('/coordinateur/enseignants');
  const refs = useApi('/public/referentiels');
  const { busy, run } = useAction();
  const form = useForm({ initialValues: { conventionId: '', salleId: '', dateSoutenance: null as Date | null, heureDebut: '09:00', presidentId: '', examinateurId: '' } });
  const eligible = (conventions.data ?? []).filter((c) => c.statut === 'SIGNEE' && c.candidature?.offre?.type === 'PFE' && !defenses.some((s) => s.convention.id === c.id));
  const chosen = eligible.find((c) => String(c.id) === form.values.conventionId);
  const people = (exclude: string) => (teachers.data ?? []).filter((t) => t.actif && t.id !== chosen?.encadrant?.id && String(t.id) !== exclude).map((t) => ({ value: String(t.id), label: fullName(t) }));
  return (
    <form onSubmit={form.onSubmit(async (v) => {
      const body = {
        conventionId: Number(v.conventionId), salleId: Number(v.salleId), presidentId: Number(v.presidentId), examinateurId: Number(v.examinateurId),
        dateSoutenance: dayjs(v.dateSoutenance).format('YYYY-MM-DD'), heureDebut: `${v.heureDebut}:00`,
      };
      if (await run(() => api.post('/soutenances', body), 'Soutenance planifiée.')) onSaved();
    })}>
      <Stack>
        <Select label="Stage PFE" required searchable nothingFoundMessage="Aucun PFE signé à planifier" data={eligible.map((c) => ({ value: String(c.id), label: `${fullName(c.etudiant)} · ${c.sujet}` }))} {...form.getInputProps('conventionId')} />
        {chosen && <Text size="sm" c="dimmed">Encadrant : {chosen.encadrant ? fullName(chosen.encadrant) : 'à affecter avant la planification'}</Text>}
        <SimpleGrid cols={2}>
          <DateInput label="Date" required valueFormat="D MMMM YYYY" {...form.getInputProps('dateSoutenance')} />
          <TimeInput label="Heure" required {...form.getInputProps('heureDebut')} />
        </SimpleGrid>
        <Select label="Salle" required data={(refs.data?.salles ?? []).map((s: any) => ({ value: String(s.id), label: s.nom }))} {...form.getInputProps('salleId')} />
        <Select label="Président du jury" required searchable data={people(form.values.examinateurId)} {...form.getInputProps('presidentId')} />
        <Select label="Examinateur" required searchable data={people(form.values.presidentId)} {...form.getInputProps('examinateurId')} />
        <Button type="submit" loading={busy}>Planifier</Button>
      </Stack>
    </form>
  );
}

export function Defenses() {
  const { t } = useTranslation();
  const list = useApi<any[]>('/soutenances');
  const requests = useApi<any[]>('/soutenances/demandes-modification');
  const [planning, setPlanning] = useState(false);
  const { busy, run } = useAction();
  const waiting = (requests.data ?? []).filter((d) => d.statut === 'EN_ATTENTE');
  return (
    <Page title={t('coordinator.defensesTitle')} description="Planning, jurys et procès-verbaux."
      stats={[
        { label: 'Planifiées', value: list.data?.length },
        { label: 'PV validés', value: list.data?.filter((s) => s.pvValide).length },
        { label: 'À venir', value: list.data?.filter((s) => dayjs(s.dateSoutenance).isAfter(dayjs())).length },
        { label: 'Demandes de modification', value: waiting.length, hint: 'en attente' },
      ]}
      actions={<Button leftSection={<IconPlus size={16} />} onClick={() => setPlanning(true)}>Planifier</Button>}>
      {waiting.length > 0 && (
        <Card>
          <Title order={3} fz="md" mb="sm">Demandes de modification de note</Title>
          <Stack>
            {waiting.map((d) => (
              <Group key={d.id} justify="space-between">
                <Field label={`${fullName(d.demandeur)} · ${fullName(d.soutenance?.convention?.etudiant)}`}>{`${d.motif} → ${d.nouvelleNote}/20`}</Field>
                <Group gap="xs">
                  {[false, true].map((ok) => <Button key={String(ok)} size="xs" variant={ok ? 'light' : 'subtle'} color={ok ? undefined : 'red'} disabled={busy}
                    onClick={() => confirm(ok ? 'Approuver la demande' : 'Refuser la demande', 'Confirmez votre décision.', async () => {
                      if (await run(() => api.post(`/soutenances/demandes-modification/${d.id}/traiter?approuver=${ok}`), 'Demande traitée.')) { requests.reload(); list.reload(); }
                    }, !ok)}>{ok ? 'Approuver' : 'Refuser'}</Button>)}
                </Group>
              </Group>
            ))}
          </Stack>
        </Card>
      )}
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        {!list.data?.length ? <Card><Empty title="Aucune soutenance planifiée" hint="Seuls les PFE signés, avec un rapport final et un encadrant, peuvent être planifiés." /></Card> : (
          <Stack className="stagger">
            {[...list.data].sort((x, y) => `${x.dateSoutenance}${x.heureDebut}`.localeCompare(`${y.dateSoutenance}${y.heureDebut}`)).map((s) => {
              const complete = s.jury?.length > 0 && s.jury.every((j: any) => j.note != null);
              return (
                <div key={s.id} className="agenda">
                  <div className="day"><b>{dayjs(s.dateSoutenance).format('D')}</b><span>{dayjs(s.dateSoutenance).format('MMM')}</span><em>{s.heureDebut?.slice(0, 5)}</em></div>
                  <Card>
                    <Group justify="space-between"><Person name={fullName(s.convention.etudiant)} sub={`${s.salle?.nom ?? ''} · ${s.convention.sujet ?? ''}`} />
                      {s.pvValide
                        ? (s.noteFinale != null
                          ? <Badge size="lg" variant="light" color="teal">{s.noteFinale}/20{s.mention ? ` · ${s.mention}` : ''}</Badge>
                          : <Badge size="lg" variant="light" color="yellow">En attente de l'évaluation du tuteur entreprise</Badge>)
                        : <Badge variant="light" color="yellow">En attente</Badge>}
                    </Group>
                    <SimpleGrid cols={{ base: 1, sm: 3 }} mt="md">{s.jury?.map((j: any) => <Field key={j.id} label={<Badge variant="light" color={JURY_COLORS[j.roleJury] ?? 'gray'}>{JURY[j.roleJury]}</Badge>}>{`${fullName(j.enseignant)} · ${j.note ?? '—'}`}</Field>)}</SimpleGrid>
                    <Group justify="flex-end" mt="md">
                      {s.pvValide
                        ? <Button size="xs" variant="default" leftSection={<IconEye size={14} />} onClick={() => run(() => api.download(`/soutenances/${s.id}/pv-pdf`, `pv-${s.id}.pdf`))}>Procès-verbal</Button>
                        : <Button size="xs" disabled={!complete || busy} title={complete ? undefined : 'Toutes les notes sont requises'}
                            onClick={() => confirm('Valider le PV', 'Les notes seront verrouillées.', async () => { if (await run(() => api.post(`/soutenances/${s.id}/valider-pv`), 'PV validé.')) list.reload(); })}>Valider le PV</Button>}
                    </Group>
                  </Card>
                </div>
              );
            })}
          </Stack>
        )}
      </Loading>
      <Modal opened={planning} onClose={() => setPlanning(false)} title="Planifier une soutenance" size="lg">
        <PlanForm defenses={list.data ?? []} onSaved={() => { setPlanning(false); list.reload(); }} />
      </Modal>
    </Page>
  );
}

const LOCKED_RG41_KEYS = new Set(['POIDS_JURY_PFE', 'POIDS_TUTEUR_PFE']);

function Parameter({ p, onSaved }: { p: any; onSaved: () => void }) {
  const locked = LOCKED_RG41_KEYS.has(p.cle);
  const [v, setV] = useState<string>(p.valeur);
  const { busy, run } = useAction();
  return (
    <Group justify="space-between" p="md" wrap="nowrap">
      <div><Text size="sm" fw={550}>{p.description || p.cle}</Text><Text size="xs" c="dimmed">{p.cle}</Text></div>
      <Group gap="xs" wrap="nowrap">
        {locked ? (
          <>
            <Badge variant="light" color="gray">Verrouillé · RG41</Badge>
            <TextInput aria-label={p.description || p.cle} w={90} value={p.valeur} readOnly disabled />
          </>
        ) : (
          <>
            <TextInput aria-label={p.description || p.cle} w={90} value={v} onChange={(e) => setV(e.currentTarget.value)} />
            <Button size="xs" variant="light" loading={busy} disabled={v === p.valeur} onClick={async () => {
              if (await run(() => api.put(`/coordinateur/parametres/${p.cle}`, { valeur: v }), 'Paramètre enregistré.')) onSaved();
            }}>OK</Button>
          </>
        )}
      </Group>
    </Group>
  );
}

export function Admin() {
  const { t } = useTranslation();
  const [tab, setTab] = useState(() => new URLSearchParams(window.location.search).get('tab') ?? 'teachers');
  const [role, setRole] = useState('');
  const [adding, setAdding] = useState(false);
  const teachers = useApi<any[]>('/coordinateur/enseignants');
  const accounts = useApi<any[]>('/coordinateur/comptes');
  const params = useApi<any[]>('/coordinateur/parametres');
  const history = useApi<any[]>('/coordinateur/historique');
  const [q, setQ] = useState(() => new URLSearchParams(window.location.search).get('q') ?? '');
  const { busy, run } = useAction();
  const form = useForm({ initialValues: { prenom: '', nom: '', email: '', password: '', telephone: '', departement: '', specialite: '' } });
  const exportAccounts = () => {
    const cell = (v: unknown) => `"${String(v ?? '').replace(/"/g, '""').replace(/^[=+\-@]/, "'$&")}"`;
    const rows = [['Nom', 'E-mail', 'Rôle', 'Actif'], ...found.map((c) => [fullName(c), c.email, ROLES[c.role], c.actif ? 'Oui' : 'Non'])];
    const url = URL.createObjectURL(new Blob(['\ufeff' + rows.map((r) => r.map(cell).join(';')).join('\n')], { type: 'text/csv' }));
    saveFile(url, 'comptes.csv');
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  };
  const found = (accounts.data ?? []).filter((c) => !role || c.role === role).filter((c) => `${fullName(c)} ${c.email}`.toLowerCase().includes(q.toLowerCase()));

  return (
    <Page title={t('coordinator.adminTitle')} description="Comptes, règles et historique du département."
      stats={[
        { label: 'Enseignants', value: teachers.data?.length },
        { label: 'Comptes', value: accounts.data?.length },
        { label: 'Comptes actifs', value: accounts.data?.filter((c) => c.actif).length },
        { label: 'Actions enregistrées', value: history.data?.length },
      ]}
      actions={tab === 'teachers' && <Button leftSection={<IconPlus size={16} />} onClick={() => setAdding(true)}>Ajouter un enseignant</Button>}>
      <Tabs value={tab} onChange={(v) => setTab(v!)}>
        <Tabs.List>
          <Tabs.Tab value="teachers">Enseignants</Tabs.Tab><Tabs.Tab value="accounts">Comptes</Tabs.Tab><Tabs.Tab value="params">Règles</Tabs.Tab><Tabs.Tab value="history">Historique</Tabs.Tab>
        </Tabs.List>
      </Tabs>
      {tab === 'teachers' && <Loading {...teachers} hasData={!!teachers.data} retry={teachers.reload}>
        {!teachers.data?.length ? <Card><Empty title="Aucun enseignant" /></Card> : (
          <SimpleGrid cols={{ base: 1, xs: 2, lg: 3 }} className="stagger">
            {teachers.data.map((t) => (
              <Card key={t.id} className="lift" ta="center">
                <Stack align="center" gap={6}>
                  <Avatar size={68} radius={999} style={{ background: 'var(--avatar-bg)', color: 'var(--avatar-ink)', fontWeight: 700 }}>{initials(fullName(t))}</Avatar>
                  <Text fw={650} ff="heading" mt={4}>{fullName(t)}</Text>
                  <Badge variant="light">{t.specialite || t.departement || 'Enseignant'}</Badge>
                  <Text size="sm" c="dimmed" style={{ overflowWrap: 'anywhere' }}>{t.email}</Text>
                  <Text size="sm" c="dimmed">{t.telephone}</Text>
                </Stack>
              </Card>
            ))}
          </SimpleGrid>
        )}
      </Loading>}
      {tab === 'accounts' && <Loading {...accounts} hasData={!!accounts.data} retry={accounts.reload}>
        <Group gap="xs">
          <TextInput style={{ flex: 1, minWidth: 220 }} aria-label="Rechercher un compte" placeholder="Rechercher par nom ou e-mail" value={q} onChange={(e) => setQ(e.currentTarget.value)} />
          <Select aria-label="Filtrer par rôle" placeholder="Tous les rôles" clearable value={role || null} onChange={(v) => setRole(v ?? '')}
            data={['ETUDIANT', 'ENTREPRISE', 'ENSEIGNANT'].map((value) => ({ value, label: ROLES[value as keyof typeof ROLES] }))} />
          <Button variant="default" leftSection={<IconDownload size={16} />} onClick={exportAccounts}>Exporter ({found.length})</Button>
        </Group>
        <DataTable head={['Compte', 'Rôle', 'Actif']} minWidth={480} empty={<Empty title="Aucun compte trouvé" />} rows={found.map((c) => (
          <Table.Tr key={c.id}>
            <Table.Td><Person name={fullName(c) || c.email} sub={c.email} /></Table.Td><Table.Td>{ROLES[c.role]}</Table.Td>
            <Table.Td><Switch aria-label={`Compte ${c.email} actif`} checked={c.actif} disabled={busy} onChange={() => confirm(c.actif ? 'Désactiver le compte' : 'Réactiver le compte', c.email, async () => {
              if (await run(() => api.patch(`/coordinateur/comptes/${c.id}/actif?actif=${!c.actif}`), 'Compte mis à jour.')) accounts.reload();
            }, c.actif)} /></Table.Td>
          </Table.Tr>
        ))} />
      </Loading>}
      {tab === 'params' && <Loading {...params} hasData={!!params.data} retry={params.reload}>
        <Card padding={0}>{params.data?.map((p) => <Parameter key={p.cle + p.valeur} p={p} onSaved={params.reload} />)}</Card>
      </Loading>}
      {tab === 'history' && <Loading {...history} hasData={!!history.data} retry={history.reload}>
        <DataTable head={['Date', 'Action', 'Élément', 'Par', 'Motif']} empty={<Empty title="Aucune action enregistrée" />} rows={(history.data ?? []).map((h) => (
          <Table.Tr key={h.id}><Table.Td><Text size="sm">{dateTime(h.dateAction)}</Text></Table.Td><Table.Td><Badge variant="light">{h.action.replace(/_/g, ' ')}</Badge></Table.Td>
            <Table.Td><Text size="sm">{h.entiteType} n° {h.entiteId}</Text></Table.Td><Table.Td><Text size="sm">{fullName(h.acteur)}</Text></Table.Td><Table.Td><Text size="sm">{h.motif || '—'}</Text></Table.Td></Table.Tr>
        ))} />
      </Loading>}
      <Modal opened={adding} onClose={() => setAdding(false)} title="Ajouter un enseignant">
        <form onSubmit={form.onSubmit(async (v) => {
          if (await run(() => api.post('/coordinateur/enseignants', v), 'Enseignant ajouté.')) { form.reset(); setAdding(false); teachers.reload(); accounts.reload(); }
        })}>
          <Stack>
            <SimpleGrid cols={2}><TextInput label="Prénom" required {...form.getInputProps('prenom')} /><TextInput label="Nom" required {...form.getInputProps('nom')} /></SimpleGrid>
            <TextInput label="E-mail" type="email" required {...form.getInputProps('email')} />
            <PasswordInput label="Mot de passe initial" required autoComplete="new-password" {...form.getInputProps('password')} />
            <TextInput label="Téléphone" {...form.getInputProps('telephone')} />
            <TextInput label="Département" {...form.getInputProps('departement')} />
            <TextInput label="Spécialité" {...form.getInputProps('specialite')} />
            <Button type="submit" loading={busy}>Créer le compte</Button>
          </Stack>
        </form>
      </Modal>
    </Page>
  );
}
