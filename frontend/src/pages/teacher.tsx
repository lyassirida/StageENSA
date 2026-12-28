import { Activity } from '../ui/dashboard';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Badge, Button, Card, Drawer, Group, Modal, NumberInput, SimpleGrid, Stack, Text, Textarea, Title } from '@mantine/core';
import { IconEye, } from '../ui/icons';
import { api } from '../lib/api';
import { useAction, useApi } from '../lib/hooks';
import { date, fullName, JURY, JURY_COLORS, JURY_HEX } from '../lib/format';
import { useAuth } from '../app/auth';
import { Empty, Field, Loading, Page, Person, Status, Timeline } from '../ui';
import { Reports } from '../ui/internship';

const STATUS_HEX: Record<string, string> = { SIGNEE: '#0ca678', VALIDEE: '#1971c2', CONFIRMEE: '#0ca678', A_VALIDER: '#f08c00', BROUILLON: '#868e96', REFUSEE: '#e03131' };
const rank = (s: string) => ({ SIGNEE: 0, VALIDEE: 1, CONFIRMEE: 2, A_VALIDER: 3, BROUILLON: 4, REFUSEE: 5 } as Record<string, number>)[s] ?? 6;

export function Supervision() {
  const { t } = useTranslation();
  const list = useApi<any[]>('/conventions/enseignant');
  const [open, setOpen] = useState<any>(null);
  const { run } = useAction();
  return (
    <Page title={t('teacher.supervisionTitle')} description="Les stagiaires que vous suivez cette année."
      stats={[
        { label: 'Stagiaires', value: list.data?.length },
        { label: 'Stages signés', value: list.data?.filter((c) => c.statut === 'SIGNEE').length },
        { label: 'PFE', value: list.data?.filter((c) => c.candidature?.offre?.type === 'PFE').length },
        { label: 'Entreprises', value: new Set((list.data ?? []).map((c) => c.entreprise.id)).size },
      ]}>
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        {!list.data?.length ? <Card><Empty title="Aucun stagiaire affecté" hint="Le coordinateur vous affecte les étudiants à encadrer." /></Card> : (
          <SimpleGrid cols={{ base: 1, md: 2 }} spacing="lg" className="stagger">
            {[...list.data].sort((a: any, b: any) => rank(a.statut) - rank(b.statut)).map((c: any) => (
              <Card key={c.id} className="lift stripe" style={{ '--s': STATUS_HEX[c.statut] ?? 'var(--acc)' } as React.CSSProperties}>
                <Group justify="space-between" wrap="nowrap"><Person name={fullName(c.etudiant)} sub={c.entreprise.raisonSociale} /><Status value={c.statut} /></Group>
                <Text fw={600} mt="md" ff="heading">{c.sujet || c.candidature?.offre?.titre}</Text>
                <Timeline start={c.dateDebut} end={c.dateFin} />
                <Button mt="md" variant="light" onClick={() => setOpen(c)}>Suivre le stage</Button>
              </Card>
            ))}
          </SimpleGrid>
        )}
      </Loading>
      <Activity />
      <Drawer opened={!!open} onClose={() => setOpen(null)} title={open ? fullName(open.etudiant) : ''}>
        {open && (
          <Stack>
            <Field label="Missions">{open.missions}</Field>
            <Field label="Tuteur en entreprise">{[open.tuteurEntreprise, open.tuteurEmail, open.tuteurTelephone].filter(Boolean).join('\n')}</Field>
            {open.pdfDisponible && <Button variant="default" leftSection={<IconEye size={16} />} onClick={() => run(() => api.download(`/conventions/${open.id}/pdf`, `convention-${open.numeroUnique}.pdf`))}>Convention PDF</Button>}
            <Reports conventionId={open.id} mode="reviewer" />
          </Stack>
        )}
      </Drawer>
    </Page>
  );
}

export function Juries() {
  const { t } = useTranslation();
  const { user } = useAuth();
  const list = useApi<any[]>('/soutenances/enseignant');
  const requests = useApi<any[]>('/soutenances/mes-demandes-modification');
  const { busy, run } = useAction();
  const [notes, setNotes] = useState<Record<number, number | string>>({});
  const [change, setChange] = useState<any>(null);
  const [motif, setMotif] = useState('');
  const [newNote, setNewNote] = useState<number | string>('');

  return (
    <Page title={t('teacher.juriesTitle')} description="Saisissez votre note après chaque soutenance."
      stats={[
        { label: 'Soutenances', value: list.data?.length },
        { label: 'À noter', value: list.data?.filter((s) => s.jury?.some((j: any) => j.enseignant.id === user!.id && j.note == null)).length },
        { label: 'PV validés', value: list.data?.filter((s) => s.pvValide).length },
        { label: 'Demandes de modification', value: requests.data?.length },
      ]}>
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        {!list.data?.length ? <Card><Empty title="Aucune soutenance prévue" /></Card> : list.data.map((s) => {
          const mine = s.jury?.find((j: any) => j.enseignant.id === user!.id);
          const value = notes[s.id] ?? mine?.note ?? '';
          return (
            <Card key={s.id} className="stripe" style={{ '--s': JURY_HEX[mine?.roleJury ?? ''] ?? 'var(--a)' } as React.CSSProperties}>
              <Group justify="space-between" align="flex-start">
                <Person name={fullName(s.convention.etudiant)} sub={s.convention.sujet} />
                <Badge variant="light" color={JURY_COLORS[mine?.roleJury ?? ''] ?? 'gray'}>{JURY[mine?.roleJury] ?? 'Jury'}</Badge>
              </Group>
              <SimpleGrid cols={{ base: 2, sm: 4 }} mt="md">
                <Field label="Date">{date(s.dateSoutenance)}</Field>
                <Field label="Heure">{s.heureDebut?.slice(0, 5)}</Field>
                <Field label="Salle">{s.salle?.nom}</Field>
                <Field label="Note finale">{s.pvValide ? `${s.noteFinale}/20` : 'PV non validé'}</Field>
              </SimpleGrid>
              <Group mt="md" align="flex-end" justify="space-between">
                {!s.notesVerrouillees ? (
                  <Group align="flex-end">
                    <NumberInput label="Votre note /20" w={140} min={0} max={20} clampBehavior="strict" decimalScale={2} value={value} onChange={(v) => setNotes((n) => ({ ...n, [s.id]: v }))} />
                    <Button loading={busy} disabled={value === ''} onClick={async () => {
                      if (await run(() => api.post(`/soutenances/${s.id}/note`, { note: Number(value) }), 'Note enregistrée.')) list.reload();
                    }}>Enregistrer</Button>
                  </Group>
                ) : (
                  <Button variant="default" onClick={() => { setChange(s); setMotif(''); setNewNote(mine?.note ?? ''); }}>Demander une modification de note</Button>
                )}
                {s.pvValide && <Button variant="subtle" leftSection={<IconEye size={16} />} onClick={() => run(() => api.download(`/soutenances/${s.id}/pv-pdf`, `pv-${s.id}.pdf`))}>Procès-verbal</Button>}
              </Group>
            </Card>
          );
        })}
      </Loading>
      {!!requests.data?.length && (
        <Card>
          <Title order={3} fz="md" mb="sm">Vos demandes de modification</Title>
          <Stack>
            {requests.data.map((d) => (
              <Group key={d.id} justify="space-between" wrap="nowrap">
                <Field label={fullName(d.soutenance?.convention?.etudiant)}>{d.motif} · nouvelle note {d.nouvelleNote}/20</Field>
                <Status value={d.statut} />
              </Group>
            ))}
          </Stack>
        </Card>
      )}
      <Modal opened={!!change} onClose={() => setChange(null)} title="Modifier une note verrouillée">
        <Stack>
          <Textarea label="Motif" required autosize minRows={3} value={motif} onChange={(e) => setMotif(e.currentTarget.value)} />
          <NumberInput label="Nouvelle note /20" min={0} max={20} clampBehavior="strict" value={newNote} onChange={setNewNote} />
          <Button loading={busy} disabled={!motif.trim() || newNote === ''} onClick={async () => {
            if (await run(() => api.post(`/soutenances/${change.id}/demande-modification`, { motif, nouvelleNote: Number(newNote) }), 'Demande envoyée.')) {
              setChange(null); requests.reload();
            }
          }}>Envoyer la demande</Button>
        </Stack>
      </Modal>
    </Page>
  );
}
