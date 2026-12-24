import { useState } from 'react';
import { Badge, Button, Card, Checkbox, Divider, Group, Stack, Text, TextInput, Textarea, Title } from '@mantine/core';
import { IconDownload } from './icons';
import { api } from '../lib/api';
import { useAction, useApi } from '../lib/hooks';
import { dateTime, fullName } from '../lib/format';
import { Empty, Field, Loading, PdfPicker } from '.';

/** Progress reports of a convention. Students deposit; teachers and companies comment. */
export function Reports({ conventionId, mode }: { conventionId: number; mode: 'student' | 'reviewer' }) {
  const list = useApi<any[]>(`/suivi/conventions/${conventionId}/rapports`);
  const { busy, run } = useAction();
  const [titre, setTitre] = useState('');
  const [resume, setResume] = useState('');
  const [estFinal, setFinal] = useState(false);
  const [drafts, setDrafts] = useState<Record<number, string>>({});

  return (
    <Stack>
      <Title order={3} fz="md">Rapports</Title>
      {mode === 'student' && (
        <Card>
          <Stack>
            <TextInput label="Titre du rapport" value={titre} onChange={(e) => setTitre(e.currentTarget.value)} />
            <Textarea label="Résumé" autosize minRows={2} value={resume} onChange={(e) => setResume(e.currentTarget.value)} />
            <Group justify="space-between">
              <Checkbox label="C'est le rapport final" checked={estFinal} onChange={(e) => setFinal(e.currentTarget.checked)} />
              {titre.trim()
                ? <PdfPicker label="Choisir le PDF et déposer" loading={busy} onPick={async (file) => {
                    const d = new FormData();
                    d.append('titre', titre.trim()); d.append('resume', resume); d.append('estFinal', String(estFinal)); d.append('file', file);
                    if (await run(() => api.post(`/suivi/conventions/${conventionId}/rapports`, d), 'Rapport déposé.')) {
                      setTitre(''); setResume(''); setFinal(false); list.reload();
                    }
                  }} />
                : <Text size="sm" c="dimmed">Saisissez un titre pour déposer le PDF.</Text>}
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
                <Button size="xs" variant="default" leftSection={<IconDownload size={14} />}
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
