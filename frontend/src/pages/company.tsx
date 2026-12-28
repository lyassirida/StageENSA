import { Activity } from '../ui/dashboard';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import {
  Alert, Button, Card, Checkbox, Drawer, Group, Menu, ActionIcon, Modal, MultiSelect, NumberInput, Select, SimpleGrid, Stack, Text, Badge,
  TextInput, Textarea, Title,
} from '@mantine/core';
import { DateInput, DateTimePicker } from '@mantine/dates';
import { useForm } from '@mantine/form';
import { IconEye, IconDots, IconPlus } from '../ui/icons';
import dayjs from 'dayjs';
import { api } from '../lib/api';
import { useAction, useApi } from '../lib/hooks';
import { date, dateTime, fullName, STATUS, TYPES } from '../lib/format';
import { useAuth } from '../app/auth';
import { askReason, confirm, Empty, Field, Loading, Page, Person, Status, Timeline } from '../ui';
import { Amendments, Reports } from '../ui/internship';

const toDate = (v?: string) => (v ? dayjs(v).toDate() : null);
const iso = (d: Date | null) => (d ? dayjs(d).format('YYYY-MM-DD') : null);

function OfferForm({ offer, onSaved }: { offer: any; onSaved: () => void }) {
  const refs = useApi('/public/referentiels');
  const { busy, run } = useAction();
  const isPublishedEdit = offer.statut === 'PUBLIEE';
  const isRefusedEdit = offer.statut === 'REFUSEE';
  const form = useForm({
    initialValues: {
      titre: offer.titre ?? '', type: offer.type ?? 'PFE', lieu: offer.lieu ?? '', dureeMois: offer.dureeMois ?? 4,
      nombrePlaces: offer.nombrePlaces ?? 1, dateDebut: toDate(offer.dateDebut), dateFin: toDate(offer.dateFin),
      dateLimite: toDate(offer.dateLimite), filiereIds: (offer.filieresConcernees ?? []).map((f: any) => String(f.id)) as string[],
      description: offer.description ?? '', competencesDemandees: offer.competencesDemandees ?? '',
      descriptionComplementaire: offer.descriptionComplementaire ?? '',
    },
  });
  const save = async (soumettre: boolean) => {
    if (form.validate().hasErrors) return;
    const v = form.values;
    const body = isPublishedEdit
      ? { descriptionComplementaire: v.descriptionComplementaire, dateLimite: iso(v.dateLimite) }
      : { ...v, dateDebut: iso(v.dateDebut), dateFin: iso(v.dateFin), dateLimite: iso(v.dateLimite), filiereIds: v.filiereIds.map(Number), soumettre };
    const successMsg = isPublishedEdit
      ? 'Offre publiée mise à jour (RG12).'
      : isRefusedEdit
        ? 'Offre corrigée et remise en brouillon (RG9). Vous pouvez maintenant la soumettre.'
        : soumettre
          ? 'Offre envoyée en validation.'
          : 'Brouillon enregistré.';
    const ok = await run(async () => {
      if (!offer.id) return api.post('/offres', body);
      await api.put(`/offres/${offer.id}`, body);
      if (soumettre && !isPublishedEdit && !isRefusedEdit) await api.post(`/offres/${offer.id}/soumettre`);
    }, successMsg);
    if (ok) onSaved();
  };
  return (
    <Stack>
      {isPublishedEdit && (
        <Alert color="yellow">
          Offre publiée (RG12) : seuls la <strong>description complémentaire</strong> et la <strong>date limite</strong> peuvent être modifiés.
        </Alert>
      )}
      {isRefusedEdit && (
        <Alert color="red" title="Offre refusée (RG9)">
          {offer.motifRefus ? `Motif : ${offer.motifRefus}. ` : ''}Enregistrer la correction remet l'offre en brouillon avant une nouvelle soumission.
        </Alert>
      )}
      <TextInput label="Intitulé du poste" required disabled={isPublishedEdit} {...form.getInputProps('titre')} />
      <SimpleGrid cols={2}>
        <Select label="Type" allowDeselect={false} disabled={isPublishedEdit} data={Object.entries(TYPES).map(([value, label]) => ({ value, label }))} {...form.getInputProps('type')} />
        <TextInput label="Lieu" disabled={isPublishedEdit} {...form.getInputProps('lieu')} />
        <NumberInput label="Durée (mois)" min={1} max={12} disabled={isPublishedEdit} {...form.getInputProps('dureeMois')} />
        <NumberInput label="Postes" min={1} disabled={isPublishedEdit} {...form.getInputProps('nombrePlaces')} />
        <DateInput label="Début" valueFormat="D MMMM YYYY" disabled={isPublishedEdit} {...form.getInputProps('dateDebut')} />
        <DateInput label="Fin" valueFormat="D MMMM YYYY" disabled={isPublishedEdit} {...form.getInputProps('dateFin')} />
      </SimpleGrid>
      <DateInput label="Date limite de candidature" valueFormat="D MMMM YYYY" {...form.getInputProps('dateLimite')} />
      <MultiSelect label="Filières concernées" searchable hidePickedOptions disabled={isPublishedEdit} data={(refs.data?.filieres ?? []).map((f: any) => ({ value: String(f.id), label: f.code }))} {...form.getInputProps('filiereIds')} />
      <Textarea label="Description" autosize minRows={4} disabled={isPublishedEdit} {...form.getInputProps('description')} />
      <Textarea label="Compétences demandées" autosize minRows={2} disabled={isPublishedEdit} {...form.getInputProps('competencesDemandees')} />
      <Textarea label="Compléments (facultatif)" autosize minRows={2} {...form.getInputProps('descriptionComplementaire')} />
      <Group justify="flex-end">
        {isPublishedEdit ? (
          <Button loading={busy} onClick={() => save(false)}>Enregistrer les modifications</Button>
        ) : isRefusedEdit ? (
          <Button loading={busy} onClick={() => save(false)}>Corriger et remettre en brouillon</Button>
        ) : (
          <>
            <Button variant="default" disabled={busy} onClick={() => save(false)}>Enregistrer le brouillon</Button>
            <Button loading={busy} onClick={() => save(true)}>Envoyer en validation</Button>
          </>
        )}
      </Group>
    </Stack>
  );
}

export function CompanyOffers() {
  const { user } = useAuth();
  const { t } = useTranslation();
  const list = useApi<any[]>('/offres/entreprise');
  const candidates = useApi<any[]>('/candidatures/entreprise');
  const [editing, setEditing] = useState<any>(null);
  const { run } = useAction();
  const act = async (fn: () => Promise<unknown>, ok: string) => { if (await run(fn, ok)) list.reload(); };
  const STATUSES: [string, string, string[], string][] = [
    ['PUBLIEE', 'Publiées', ['PUBLIEE'], '#2fbfa5'],
    ['EN_ATTENTE', 'En validation', ['EN_ATTENTE'], '#e0a83e'],
    ['BROUILLON', 'Brouillons', ['BROUILLON'], '#8a9199'],
    ['REFUSEE', 'Refusées', ['REFUSEE'], '#e05d5d'],
    ['AUTRES', 'Autres', [], '#9b7ede'],
  ];
  const EMPTY: Record<string, [string, string]> = {
    PUBLIEE: ['Aucune offre publiée', 'Publiez une offre pour la rendre visible aux étudiants.'],
    EN_ATTENTE: ['Aucune offre en validation', 'Vos offres soumises apparaissent ici pendant la validation du coordinateur.'],
    BROUILLON: ['Aucun brouillon', 'Vos offres pas encore envoyées sont gardées ici.'],
    REFUSEE: ['Aucune offre refusée', 'Les offres refusées par le coordinateur apparaissent ici avec le motif.'],
    AUTRES: ['Aucune autre offre', ''],
  };
  const grouped = (keys: string[]) => (list.data ?? []).filter((o: any) => keys.length ? keys.includes(o.statut) : !['PUBLIEE', 'EN_ATTENTE', 'BROUILLON', 'REFUSEE'].includes(o.statut));
  const [tab, setTab] = useState<string | null>(null);
  const active = STATUSES.find(([k, , keys]) => k === tab) ?? STATUSES.find(([, , keys]) => grouped(keys).length > 0) ?? STATUSES[0];
  const items = grouped(active[2]);

  return (
    <Page title={t('company.offersTitle')} description={user!.raisonSociale}
      stats={[
        { label: 'Offres publiées', value: list.data?.filter((o) => o.statut === 'PUBLIEE').length },
        { label: 'En validation', value: list.data?.filter((o) => o.statut === 'EN_ATTENTE').length, hint: 'chez le coordinateur' },
        { label: 'Postes proposés', value: list.data?.reduce((n, o) => n + (o.nombrePlaces ?? 0), 0) },
        { label: 'Candidatures reçues', value: candidates.data?.length, hint: `${candidates.data?.filter((c) => c.statut === 'SOUMISE').length ?? 0} à examiner` },
      ]}
      actions={<Button leftSection={<IconPlus size={16} />} onClick={() => setEditing({})} disabled={user!.validee === false}>Nouvelle offre</Button>}>
      {user!.validee === false && <Alert color="yellow">Votre entreprise attend la validation d'un coordinateur avant de publier.</Alert>}
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        {!list.data?.length ? <Card><Empty title="Aucune offre pour le moment" hint="Créez votre première offre pour recevoir des candidatures." /></Card> : (<>
          <div className="offre-btns">
            {STATUSES.filter(([, , keys]) => keys.length ? true : grouped(keys).length > 0).map(([k, label, keys, hex]) => (
              <button key={k} type="button" onClick={() => setTab(k)} className={`offre-btn${active[0] === k ? ' on' : ''}`} style={{ '--s': hex } as React.CSSProperties}>
                <i />{label}<span className="cnt">{grouped(keys).length}</span>
              </button>
            ))}
          </div>
          {items.length ? (
            <SimpleGrid cols={{ base: 1, sm: 2, lg: 3 }} className="stagger">
            {items.map((o) => (
              <Card key={o.id} className="lift stripe" style={{ '--s': `var(--mantine-color-${STATUS[o.statut]?.[1] ?? 'gray'}-5)` } as React.CSSProperties}>
                <Group justify="space-between" mb="md" wrap="nowrap">
                  <Status value={o.statut} />
                  {!o.anneeCloturee && (
                    <Menu position="bottom-end">
                      <Menu.Target><ActionIcon variant="subtle" color="gray" aria-label="Actions"><IconDots size={18} /></ActionIcon></Menu.Target>
                      <Menu.Dropdown>
                        <Menu.Item onClick={() => setEditing(o)}>
                          {o.statut === 'REFUSEE' ? 'Corriger (RG9)' : o.statut === 'PUBLIEE' ? 'Modifier (RG12)' : 'Modifier'}
                        </Menu.Item>
                        {o.statut === 'BROUILLON' && <Menu.Item onClick={() => act(() => api.post(`/offres/${o.id}/soumettre`), 'Offre envoyée en validation.')}>Envoyer en validation</Menu.Item>}
                        <Menu.Item color="red" onClick={() => confirm('Retirer cette offre', 'Elle sera supprimée, ou clôturée si elle a déjà des candidatures.', () => act(() => api.del(`/offres/${o.id}`), 'Offre retirée.'), true)}>Supprimer / clôturer</Menu.Item>
                      </Menu.Dropdown>
                    </Menu>
                  )}
                </Group>
                <Text fw={600} fz="lg" lh={1.3} ff="heading">{o.titre}</Text>
                <Text size="sm" c={o.motifRefus ? 'red' : 'dimmed'} mt={6}>{o.motifRefus || `${TYPES[o.type]} · ${o.lieu ?? ''}`}</Text>
                <Group justify="space-between" mt="auto" pt="lg">
                  <Field label="Postes">{o.nombrePlaces}</Field>
                  <Field label="Date limite">{date(o.dateLimite)}</Field>
                </Group>
              </Card>
            ))}
            </SimpleGrid>
          ) : (
            <Card><Empty title={EMPTY[active[0]][0]} hint={EMPTY[active[0]][1]} /></Card>
          )}
        </>)}
      </Loading>
      <Activity />
      <Drawer opened={!!editing} onClose={() => setEditing(null)} title={editing?.id ? "Modifier l'offre" : 'Nouvelle offre'}>
        {editing && <OfferForm offer={editing} onSaved={() => { setEditing(null); list.reload(); }} />}
      </Drawer>
    </Page>
  );
}

function Candidate({ id, onChange }: { id: number; onChange: () => void }) {
  const detail = useApi(`/candidatures/${id}/details`);
  const { busy, run } = useAction();
  const [when, setWhen] = useState<Date | null>(null);
  const [where, setWhere] = useState('');
  const [notes, setNotes] = useState('');
  const c = detail.data;
  const act = async (path: string, ok: string, body?: Record<string, unknown>) => {
    if (await run(() => api.post(`/candidatures/${id}/${path}`, body), ok)) { detail.reload(); onChange(); }
  };
  return (
    <Loading {...detail} hasData={!!c} retry={detail.reload}>
      {c && (
        <Stack>
          <Group justify="space-between"><Person name={fullName(c.etudiant)} sub={`${c.etudiant.filiereCode} · ${c.etudiant.anneeEtude}e année`} /><Status value={c.statut} /></Group>
          <SimpleGrid cols={2}>
            <Field label="E-mail">{c.etudiant.email}</Field>
            <Field label="Téléphone">{c.etudiant.telephone}</Field>
            <Field label="Offre">{c.offre.titre}</Field>
            <Field label="Reçue le">{date(c.dateCandidature)}</Field>
          </SimpleGrid>
          <Field label="Compétences">{c.etudiant.competences}</Field>
          <Field label="Liens">{c.etudiant.liensProfessionnels}</Field>
          <Field label="Lettre de motivation">{c.lettreMotivation}</Field>
          {c.message && <Field label="Message">{c.message}</Field>}
          {c.entretien && <Alert color="grape" title={`Entretien le ${dateTime(c.entretien.dateHeure)}`}>{c.entretien.lieuOuLien}</Alert>}
          {c.motifRefus && <Field label="Motif du refus">{c.motifRefus}</Field>}
          {c.cvDisponible && <Button variant="default" leftSection={<IconEye size={16} />} onClick={() => run(() => api.download(`/candidatures/${id}/cv`, `cv-${c.etudiant.nom}.pdf`))}>Voir le CV</Button>}
          {['SOUMISE', 'EN_EXAMEN'].includes(c.statut) && (
            <Card>
              <Stack gap="sm">
                <Title order={3} fz="md">Planifier un entretien</Title>
                <DateTimePicker label="Date et heure" minDate={new Date()} valueFormat="D MMMM YYYY HH:mm" value={when} onChange={setWhen} />
                <TextInput label="Lieu ou lien" value={where} onChange={(e) => setWhere(e.currentTarget.value)} />
                <TextInput label="Notes" value={notes} onChange={(e) => setNotes(e.currentTarget.value)} />
                <Button variant="light" loading={busy} disabled={!when || !where.trim()}
                  onClick={() => act('entretien', 'Entretien planifié.', { dateHeure: dayjs(when).format('YYYY-MM-DDTHH:mm:ss'), lieuOuLien: where, notes })}>Planifier</Button>
              </Stack>
            </Card>
          )}
          {['SOUMISE', 'EN_EXAMEN', 'ENTRETIEN'].includes(c.statut) && (
            <Group justify="flex-end">
              <Button variant="subtle" color="red" disabled={busy} onClick={() => askReason('Refuser la candidature', (motif) => act('refuser', 'Candidature refusée.', { motif }))}>Refuser</Button>
              {c.statut === 'SOUMISE' && <Button variant="default" disabled={busy} onClick={() => act('examiner', 'Candidature en examen.')}>Mettre en examen</Button>}
              {c.statut !== 'SOUMISE' && <Button disabled={busy} onClick={() => confirm('Accepter ce candidat', "L'étudiant devra ensuite confirmer.", () => act('accepter', 'Candidat accepté.'))}>Accepter</Button>}
            </Group>
          )}
        </Stack>
      )}
    </Loading>
  );
}

const PREVIEW = 3;

export function CompanyApplications() {
  const { t } = useTranslation();
  const list = useApi<any[]>('/candidatures/entreprise');
  const [open, setOpen] = useState<number | null>(null);
  const [q, setQ] = useState(() => new URLSearchParams(window.location.search).get('q') ?? '');
  const [offer, setOffer] = useState<string | null>(null);
  const shown = (list.data ?? []).filter((c) => (!offer || c.offre.titre === offer) && fullName(c.etudiant).toLowerCase().includes(q.trim().toLowerCase()));
  const columns: [string, string, string[]][] = [
    ['Nouvelles', 'blue', ['SOUMISE']],
    ['En cours', 'grape', ['EN_EXAMEN', 'ENTRETIEN']],
    ['Traitées', 'teal', ['ACCEPTEE', 'CONFIRMEE', 'REFUSEE', 'RETIREE', 'ANNULEE']],
  ];
  const [focus, setFocus] = useState<string | null>(null);
  const candidate = (c: any) => (
    <Card key={c.id} component="button" type="button" padding="lg" ta="left" className="clickable lift" onClick={() => setOpen(c.id)}>
      <Person name={fullName(c.etudiant)} sub={c.etudiant.filiere.code} />
      <Text size="sm" mt="sm" lineClamp={1}>{c.offre.titre}</Text>
      <Group justify="space-between" mt="sm"><Text size="xs" c="dimmed">{date(c.dateCandidature)}</Text><Status value={c.statut} /></Group>
    </Card>
  );
  return (
    <Page title={t('company.candidatesTitle')} description="Suivez chaque étudiant, de l'arrivée à la décision."
      stats={[
        { label: 'Reçues', value: list.data?.length },
        { label: 'Nouvelles', value: list.data?.filter((c) => c.statut === 'SOUMISE').length },
        { label: 'Entretiens', value: list.data?.filter((c) => c.statut === 'ENTRETIEN').length },
        { label: 'Retenues', value: list.data?.filter((c) => ['ACCEPTEE', 'CONFIRMEE'].includes(c.statut)).length },
      ]}>
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        <SimpleGrid cols={{ base: 1, sm: 2 }} mb="md">
          <TextInput aria-label="Rechercher un candidat" placeholder="Rechercher un candidat" value={q} onChange={(e) => setQ(e.currentTarget.value)} />
          <Select aria-label="Filtrer par offre" placeholder="Toutes les offres" clearable value={offer} onChange={setOffer}
            data={[...new Set<string>((list.data ?? []).map((c) => c.offre.titre))]} />
        </SimpleGrid>
        {focus ? (() => {
          const [title, , statuses] = columns.find((c) => c[0] === focus)!;
          const items = shown.filter((c) => statuses.includes(c.statut));
          return (
            <Stack gap="lg">
              <Group justify="space-between">
                <Title order={2} fz="lg">Candidatures {title.toLowerCase()} ({items.length})</Title>
                <Button variant="default" onClick={() => setFocus(null)}>Retour aux trois colonnes</Button>
              </Group>
              {!items.length && <Card><Empty title="Personne ici" /></Card>}
              {[...new Set<string>(items.map((c) => c.offre.titre))].map((name) => {
                const group = items.filter((c) => c.offre.titre === name);
                return (
                  <Stack key={name} gap="sm">
                    <Title order={3} fz="sm">{name} · {group.length}</Title>
                    <SimpleGrid cols={{ base: 1, sm: 2, lg: 3 }} className="stagger">{group.map(candidate)}</SimpleGrid>
                  </Stack>
                );
              })}
            </Stack>
          );
        })() : (
          <Stack gap="xl">
            {columns.map(([title, color, statuses]) => {
              const items = shown.filter((c) => statuses.includes(c.statut));
              return (
                <div key={title}>
                  <div className="group-head">
                    <span className="gbar" style={{ background: `var(--mantine-color-${color}-5)` }} />
                    {title}<span className="cnt">{items.length}</span>
                  </div>
                  {items.length === 0 ? (
                    <Card padding="lg"><Text size="sm" c="dimmed" ta="center" py="sm">Personne ici pour le moment.</Text></Card>
                  ) : (
                    <SimpleGrid cols={{ base: 1, sm: 2, lg: 3 }} spacing="lg" className="stagger">
                      {items.slice(0, PREVIEW).map(candidate)}
                    </SimpleGrid>
                  )}
                  {items.length > PREVIEW && (
                    <Group justify="center" mt="md">
                      <Button variant="light" onClick={() => { setFocus(title); window.scrollTo({ top: 0 }); }}>Voir plus ({items.length - PREVIEW})</Button>
                    </Group>
                  )}
                </div>
              );
            })}
          </Stack>
        )}
      </Loading>
      <Drawer opened={open !== null} onClose={() => setOpen(null)} title="Dossier du candidat">
        {open !== null && <Candidate id={open} onChange={list.reload} />}
      </Drawer>
    </Page>
  );
}

function Complete({ conv, onSaved }: { conv: any; onSaved: () => void }) {
  const { busy, run } = useAction();
  const form = useForm({
    initialValues: {
      sujet: conv.sujet ?? '', missions: conv.missions ?? '', tuteurEntreprise: conv.tuteurEntreprise ?? '', tuteurEmail: conv.tuteurEmail ?? '',
      tuteurTelephone: conv.tuteurTelephone ?? '', gratificationPrevue: !!conv.gratificationPrevue, montantGratification: conv.montantGratification ?? '',
    },
  });
  return (
    <form onSubmit={form.onSubmit(async (v) => {
      const body = { ...v, montantGratification: v.gratificationPrevue && v.montantGratification !== '' ? Number(v.montantGratification) : null };
      if (await run(() => api.put(`/conventions/${conv.id}/completer`, body), 'Convention envoyée en validation.')) onSaved();
    })}>
      <Stack>
        <TextInput label="Sujet du stage" required {...form.getInputProps('sujet')} />
        <Textarea label="Missions" required autosize minRows={4} {...form.getInputProps('missions')} />
        <TextInput label="Nom du tuteur" required {...form.getInputProps('tuteurEntreprise')} />
        <SimpleGrid cols={2}>
          <TextInput label="E-mail du tuteur" type="email" required {...form.getInputProps('tuteurEmail')} />
          <TextInput label="Téléphone du tuteur" {...form.getInputProps('tuteurTelephone')} />
        </SimpleGrid>
        <Checkbox label="Une gratification est prévue" {...form.getInputProps('gratificationPrevue', { type: 'checkbox' })} />
        {form.values.gratificationPrevue && <NumberInput label="Montant mensuel (MAD)" min={0} {...form.getInputProps('montantGratification')} />}
        <Button type="submit" loading={busy}>Envoyer en validation</Button>
      </Stack>
    </form>
  );
}

const SCORES = [['noteTechnique', 'Technique'], ['noteAutonomie', 'Autonomie'], ['noteCommunication', 'Communication'], ['noteIntegration', 'Intégration']] as const;

function Evaluation({ conventionId }: { conventionId: number }) {
  const current = useApi(`/suivi/conventions/${conventionId}/evaluation`);
  const { busy, run } = useAction();
  const [scores, setScores] = useState<Record<string, number | string>>({});
  const [text, setText] = useState('');
  const e = current.data;
  return (
    <Card>
      <Title order={3} fz="md" mb="sm">Évaluation du stagiaire</Title>
      {e ? <><Text fz={28} fw={650}>{e.noteGlobale}/20</Text><Text size="sm">{e.appreciation}</Text></> : (
        <Stack gap="sm">
          <SimpleGrid cols={2}>
            {SCORES.map(([k, label]) => <NumberInput key={k} label={`${label} /20`} min={0} max={20} clampBehavior="strict" value={scores[k] ?? ''} onChange={(v) => setScores((s) => ({ ...s, [k]: v }))} />)}
          </SimpleGrid>
          <Textarea label="Appréciation" autosize minRows={3} value={text} onChange={(ev) => setText(ev.currentTarget.value)} />
          <Button loading={busy} disabled={SCORES.some(([k]) => scores[k] === undefined || scores[k] === '')} onClick={() => confirm('Envoyer l’évaluation', 'Vérifiez les notes avant de confirmer.', async () => {
            if (await run(() => api.post(`/suivi/conventions/${conventionId}/evaluation`, { ...Object.fromEntries(SCORES.map(([k]) => [k, Number(scores[k])])), appreciation: text }), 'Évaluation enregistrée.')) current.reload();
          })}>Enregistrer l'évaluation</Button>
        </Stack>
      )}
    </Card>
  );
}

export function CompanyConventions() {
  const { t } = useTranslation();
  const list = useApi<any[]>('/conventions/entreprise');
  const [complete, setComplete] = useState<any>(null);
  const [follow, setFollow] = useState<any>(null);
  const { run } = useAction();
  return (
    <Page title={t('company.conventionsTitle')} description="Vos stagiaires et leurs documents."
      stats={[
        { label: 'Conventions', value: list.data?.length },
        { label: 'À compléter', value: list.data?.filter((c) => ['BROUILLON', 'REFUSEE'].includes(c.statut)).length },
        { label: 'En validation', value: list.data?.filter((c) => c.statut === 'A_VALIDER').length },
        { label: 'Signées', value: list.data?.filter((c) => c.statut === 'SIGNEE').length },
      ]}>
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        {!list.data?.length ? <Card><Empty title="Aucune convention" hint="Elle apparaît quand un étudiant confirme son stage." /></Card> : (
          <SimpleGrid cols={{ base: 1, md: 2 }} className="stagger">
            {list.data.map((c) => (
              <Card key={c.id} className="lift">
                <Group justify="space-between" wrap="nowrap"><Person name={fullName(c.etudiant)} sub={c.numeroUnique} /><Status value={c.statut} /></Group>
                <Text fw={600} mt="md" ff="heading">{c.sujet || c.candidature?.offre?.titre}</Text>
                {c.motifRefus && <Text size="sm" c="red">{c.motifRefus}</Text>}
                <Timeline start={c.dateDebut} end={c.dateFin} />
                <Group gap="xs" justify="flex-end" mt="md">
                  {c.pdfDisponible && <Button size="xs" variant="default" leftSection={<IconEye size={14} />} onClick={() => run(() => api.download(`/conventions/${c.id}/pdf`, `convention-${c.numeroUnique}.pdf`))}>PDF</Button>}
                  {['BROUILLON', 'REFUSEE', 'A_VALIDER'].includes(c.statut) && <Button size="xs" variant="light" onClick={() => setComplete(c)}>Compléter</Button>}
                  {c.statut === 'SIGNEE' && <Button size="xs" onClick={() => setFollow(c)}>Suivi</Button>}
                </Group>
              </Card>
            ))}
          </SimpleGrid>
        )}
      </Loading>
      <Modal opened={!!complete} onClose={() => setComplete(null)} title="Compléter la convention" size="lg">
        {complete && <Complete conv={complete} onSaved={() => { setComplete(null); list.reload(); }} />}
      </Modal>
      <Drawer opened={!!follow} onClose={() => setFollow(null)} title={follow ? fullName(follow.etudiant) : ''}>
        {follow && <Stack><Evaluation conventionId={follow.id} /><Amendments conventionId={follow.id} /><Reports conventionId={follow.id} mode="reviewer" /></Stack>}
      </Drawer>
    </Page>
  );
}
