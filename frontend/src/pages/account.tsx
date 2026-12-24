import { useEffect, useState } from 'react';
import { Avatar, Badge, Button, Card, Group, Modal, SimpleGrid, Stack, Text, TextInput, Textarea, Title } from '@mantine/core';
import { useForm } from '@mantine/form';
import { IconDownload, IconFileText, IconPencil } from '../ui/icons';
import { api } from '../lib/api';
import { useAction, useApi } from '../lib/hooks';
import { dateTime, initials, ROLES } from '../lib/format';
import { useAuth } from '../app/auth';
import { useNotifications } from '../app/notifications';
import { Empty, Field, Loading, Page, PdfPicker } from '../ui';

export function Notifications() {
  const { items, unreadCount, loading, error, markingId, markingAll, refreshList, markRead, markAllRead } = useNotifications();

  useEffect(() => {
    refreshList();
  }, [refreshList]);

  const hasUnread = unreadCount > 0 || Boolean(items?.some((n) => !n.lue));

  return (
    <Page title="Notifications" description={hasUnread ? `${items ? items.filter((n) => !n.lue).length : unreadCount} non lue(s)` : 'Vous êtes à jour.'}
      actions={hasUnread && <Button variant="default" loading={markingAll} onClick={markAllRead}>Tout marquer comme lu</Button>}>
      <Loading loading={loading} error={error ?? undefined} hasData={!!items} retry={refreshList}>
        {!items?.length ? <Card><Empty title="Aucune notification" /></Card> : (
          <div className="timeline stagger">
            {items.map((n) => (
              <div key={n.id} className={n.lue ? 'event' : 'event fresh'}>
                <Card
                  padding="md"
                  className={!n.lue ? 'clickable' : undefined}
                  onClick={() => { if (!n.lue) markRead(n.id); }}
                >
                  <Group justify="space-between" wrap="nowrap" align="flex-start">
                    <div>
                      <Text fw={600} size="sm">{n.titre}</Text>
                      <Text size="sm" c="dimmed">{n.message}</Text>
                      <Text size="xs" c="dimmed" mt={6}>{dateTime(n.dateCreation)}</Text>
                    </div>
                    {!n.lue && (
                      <Button
                        size="compact-sm"
                        variant="light"
                        loading={markingId === n.id}
                        disabled={markingAll}
                        onClick={(e) => { e.stopPropagation(); markRead(n.id); }}
                      >
                        Marquer lu
                      </Button>
                    )}
                  </Group>
                </Card>
              </div>
            ))}
          </div>
        )}
      </Loading>
    </Page>
  );
}

const EDITABLE: Record<string, [key: string, label: string, required?: boolean, long?: boolean][]> = {
  ETUDIANT: [['telephone', 'Téléphone'], ['competences', 'Compétences', false, true], ['liensProfessionnels', 'Liens professionnels (GitHub, LinkedIn…)', false, true]],
  ENTREPRISE: [['responsable', 'Responsable des stages', true], ['secteur', 'Secteur', true], ['ville', 'Ville', true], ['telephone', 'Téléphone'], ['siteWeb', 'Site web'], ['adresse', 'Adresse']],
  ENSEIGNANT: [['telephone', 'Téléphone'], ['departement', 'Département'], ['specialite', 'Spécialité']],
  COORDINATEUR: [['telephone', 'Téléphone']],
};

export function Account() {
  const { user } = useAuth();
  const me = useApi('/auth/me');
  const { busy, run } = useAction();
  const [editing, setEditing] = useState(false);
  const [cvPreviewUrl, setCvPreviewUrl] = useState<string | null>(null);
  const openCvPreview = async () => {
    await run(async () => {
      const res = await fetch('/api/auth/profil/etudiant/cv/preview', { credentials: 'include' });
      if (!res.ok) {
        const data = await res.json().catch(() => null);
        throw new Error(data?.message || `Impossible d'afficher le CV (${res.status}).`);
      }
      const blob = await res.blob();
      setCvPreviewUrl(URL.createObjectURL(blob));
    });
  };
  const closeCvPreview = () => {
    if (cvPreviewUrl) URL.revokeObjectURL(cvPreviewUrl);
    setCvPreviewUrl(null);
  };
  const role = user!.role;
  const fields = EDITABLE[role];
  const form = useForm<Record<string, string>>({ initialValues: {} });
  const p = me.data;
  const name = user!.raisonSociale || `${user!.prenom} ${user!.nom}`;
  const startEditing = () => {
    form.setValues(Object.fromEntries(fields.map(([k]) => [k, p[k] ?? ''])));
    setEditing(true);
  };
  const fixed: [string, any][] = [['Adresse e-mail', p?.email]];
  if (role === 'ETUDIANT') {
    fixed.push(['Numéro étudiant', p?.numeroEtudiant], ['Filière', p?.filiereLibelle || p?.filiereCode],
      ["Année d'étude", p?.anneeEtude], ['Année universitaire', p?.anneeLibelle]);
  }

  return (
    <Page title="Mon profil" description="Vos informations personnelles."
      actions={p && !editing && <Button leftSection={<IconPencil size={16} />} onClick={startEditing}>Modifier</Button>}>
      <Loading {...me} hasData={!!p} retry={me.reload}>
        {p && (
          <SimpleGrid cols={{ base: 1, md: 3 }} spacing="lg" style={{ alignItems: 'start' }}>
            <Card padding="xl" ta="center">
              <Stack align="center" gap="sm">
                <div className="halo">
                  <Avatar size={112} radius={999} variant="gradient" gradient={{ from: 'var(--a)', to: 'var(--b)', deg: 135 }}>{initials(name)}</Avatar>
                </div>
                <Title order={2} fz={22}>{name}</Title>
                <Badge variant="light" size="lg">{ROLES[role]}{p.filiereCode ? ` · ${p.filiereCode}` : ''}</Badge>
                <Text size="sm" c="dimmed" style={{ overflowWrap: 'anywhere' }}>{p.email}</Text>
              </Stack>
            </Card>
            <Stack style={{ gridColumn: 'span 2' }} className="span">
              <Card padding="xl">
                {editing ? (
                  <form onSubmit={form.onSubmit(async (v) => {
                    if (await run(() => api.put(`/auth/profil/${role.toLowerCase()}`, v), 'Profil mis à jour.')) {
                      await me.reload();
                      setEditing(false);
                    }
                  })}>
                    <Stack>
                      <Title order={3} fz="md">Modifier mes informations</Title>
                      {fields.map(([k, label, required, long]) => long
                        ? <Textarea key={k} label={label} autosize minRows={3} {...form.getInputProps(k)} />
                        : <TextInput key={k} label={label} required={required} {...form.getInputProps(k)} />)}
                      <Group justify="flex-end">
                        <Button variant="default" disabled={busy} onClick={() => setEditing(false)}>Annuler</Button>
                        <Button type="submit" loading={busy}>Enregistrer</Button>
                      </Group>
                    </Stack>
                  </form>
                ) : (
                  <Stack>
                    <Title order={3} fz="md">Informations</Title>
                    <SimpleGrid cols={{ base: 1, sm: 2 }} spacing="lg">
                      {fixed.map(([label, v]) => <Field key={label} label={label}>{v}</Field>)}
                      {fields.map(([k, label]) => <Field key={k} label={label}>{p[k]}</Field>)}
                    </SimpleGrid>
                  </Stack>
                )}
              </Card>
              {role === 'ETUDIANT' && (
                <Card padding="xl">
                  <Title order={3} fz="md">Curriculum vitæ</Title>
                  <Text size="sm" c="dimmed" mb="md">PDF joint par défaut à vos candidatures.</Text>
                  <Group>
                    <PdfPicker label="Envoyer un CV" loading={busy} onPick={async (file) => {
                      const data = new FormData(); data.append('file', file);
                      if (await run(() => api.post('/auth/profil/etudiant/cv', data), 'CV enregistré.')) me.reload();
                    }} />
                    {p.cvDisponible ? (
                      <>
                        <Button variant="light" leftSection={<IconFileText size={16} />} loading={busy} onClick={openCvPreview}>Aperçu</Button>
                        <Button variant="default" leftSection={<IconDownload size={16} />}
                          onClick={() => run(() => api.download('/auth/profil/etudiant/cv/download', 'mon-cv.pdf'))}>Télécharger</Button>
                      </>
                    ) : (
                      <Text size="sm" c="dimmed">Aucun CV déposé pour le moment.</Text>
                    )}
                  </Group>
                </Card>
              )}
            </Stack>
          </SimpleGrid>
        )}
      </Loading>
      <Modal opened={!!cvPreviewUrl} onClose={closeCvPreview} title="Aperçu du CV" size="xl">
        {cvPreviewUrl && (
          <iframe src={cvPreviewUrl} title="Aperçu du CV" style={{ width: '100%', height: '72vh', border: 0, borderRadius: 8 }} />
        )}
      </Modal>
    </Page>
  );
}
