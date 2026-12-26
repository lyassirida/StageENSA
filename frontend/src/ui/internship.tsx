import { useState } from 'react';
import dayjs from 'dayjs';
import { Alert, Badge, Button, Card, Checkbox, Divider, Group, Stack, Text, TextInput, Textarea, Title } from '@mantine/core';
import { IconEye, } from './icons';
import { api } from '../lib/api';
import { useAction, useApi } from '../lib/hooks';
import { date, dateTime, fullName } from '../lib/format';
import { Empty, Field, Loading, PdfPicker } from '.';

/** Progress reports of a convention. Students deposit; teachers and companies comment. */
export function Reports({ conventionId, mode, start, end }: { conventionId: number; mode: 'student' | 'reviewer'; start?: string; end?: string }) {
  const list = useApi<any[]>(`/suivi/conventions/${conventionId}/rapports`);
  const { busy, run } = useAction();
  const [titre, setTitre] = useState('');
  const [resume, setResume] = useState('');
  const [estFinal, setFinal] = useState(false);
  const [drafts, setDrafts] = useState<Record<number, string>>({});
  // RG34: progress reports only during the internship (and shortly after); the final report at any time.
  const early = !!start && dayjs().isBefore(dayjs(start), 'day');
  const blocked = !estFinal && early;
  const missing = !titre.trim() ? 'Saisissez un titre pour activer le dépôt.' : blocked ? `Le dépôt des rapports d'avancement ouvre le ${date(start)}.` : '';

  return (
    <Stack>
      <Title order={3} fz="md">Rapports</Title>
      {mode === 'student' && (
        <Card>
          <Stack>
            <Title order={4} fz="sm">Déposer un rapport</Title>
            {start && (
              <Alert variant="light" color={early ? 'yellow' : 'brume'}>
                Rapports d'avancement : du {date(start)} au {date(end)}, puis quelques jours après la fin du stage.
                {early && ' La période n\'est pas encore ouverte : seul le rapport final peut être déposé maintenant.'}
              </Alert>
            )}
            <TextInput label="Titre du rapport" placeholder="Ex. : Rapport d'avancement n° 1" value={titre} onChange={(e) => setTitre(e.currentTarget.value)} />
            <Textarea label="Résumé" autosize minRows={2} value={resume} onChange={(e) => setResume(e.currentTarget.value)} />
            <Checkbox label="C'est le rapport final" checked={estFinal} onChange={(e) => setFinal(e.currentTarget.checked)} />
            <Group justify="space-between">
              <Text size="sm" c="dimmed">{missing || 'Choisissez le fichier PDF à déposer.'}</Text>
              <PdfPicker label="Choisir le PDF et déposer" loading={busy} disabled={!!missing} onPick={async (file) => {
                const d = new FormData();
                d.append('titre', titre.trim()); d.append('resume', resume); d.append('estFinal', String(estFinal)); d.append('file', file);
                if (await run(() => api.post(`/suivi/conventions/${conventionId}/rapports`, d), 'Rapport déposé.')) {
                  setTitre(''); setResume(''); setFinal(false); list.reload();
                }
              }} />
            </Group>
          </Stack>
        </Card>
      )}
      <Loading {...list} hasData={!!list.data} retry={list.reload}>
        {!list.data?.length ? <Card><Empty title="Aucun rapport déposé" /></Card> : list.data.map((r) => (
          <Card key={r.id}>
            <Group justify="space-between" align="flex-start">
              <div>
                <Group gap="xs"><Text fw={600}>{r.titre}</Text>{r.estFinal && <Badge>Final</Badge>}</Group>
                <Text size="xs" c="dimmed">{dateTime(r.dateDepot)}</Text>
              </div>
              {r.fichierDisponible && (
                <Button size="xs" variant="default" leftSection={<IconEye size={14} />}
                  onClick={() => run(() => api.download(`/suivi/rapports/${r.id}/pdf`, `rapport-${r.id}.pdf`))}>PDF</Button>
              )}
            </Group>
            {r.resume && <Text size="sm" mt="sm">{r.resume}</Text>}
            {r.commentaires?.length > 0 && (
              <Stack gap="xs" mt="md">
                <Divider />
                {r.commentaires.map((c: any) => (
                  <Field key={c.id} label={`${c.auteur.raisonSociale || fullName(c.auteur)} · ${dateTime(c.dateCommentaire)}`}>{c.contenu}</Field>
                ))}
              </Stack>
            )}
            {mode === 'reviewer' && (
              <form onSubmit={async (e) => {
                e.preventDefault();
                const contenu = drafts[r.id]?.trim();
                if (contenu && await run(() => api.post(`/suivi/rapports/${r.id}/commentaires`, { contenu }), 'Commentaire ajouté.')) {
                  setDrafts((d) => ({ ...d, [r.id]: '' })); list.reload();
                }
              }}>
                <Group mt="md" wrap="nowrap">
                  <TextInput style={{ flex: 1 }} aria-label="Commentaire" placeholder="Ajouter un commentaire"
                    value={drafts[r.id] ?? ''} onChange={(e) => { const v = e.currentTarget.value; setDrafts((d) => ({ ...d, [r.id]: v })); }} />
                  <Button type="submit" variant="light" loading={busy}>Envoyer</Button>
                </Group>
              </form>
            )}
          </Card>
        ))}
      </Loading>
    </Stack>
  );
}

/** Amendments to a signed convention. */
export function Amendments({ conventionId }: { conventionId: number }) {
  const list = useApi<any[]>(`/conventions/${conventionId}/avenants`);
  const { busy, run } = useAction();
  const [objet, setObjet] = useState('');
  return (
    <Card>
      <Title order={3} fz="md" mb="sm">Avenants</Title>
      <Stack gap="sm">
        {list.data?.map((a) => (
          <Group key={a.id} justify="space-between" wrap="nowrap">
            <Field label={dateTime(a.dateDemande)}>{a.objetModification}</Field>
            <Badge variant="light">{a.statut.replace(/_/g, ' ')}</Badge>
          </Group>
        ))}
        <Group align="flex-end" wrap="nowrap">
          <TextInput style={{ flex: 1 }} label="Demander une modification" value={objet} onChange={(e) => setObjet(e.currentTarget.value)} />
          <Button variant="light" loading={busy} disabled={!objet.trim()} onClick={async () => {
            if (await run(() => api.post(`/conventions/${conventionId}/avenants`, { objetModification: objet.trim() }), 'Avenant demandé.')) {
              setObjet(''); list.reload();
            }
          }}>Envoyer</Button>
        </Group>
      </Stack>
    </Card>
  );
}
