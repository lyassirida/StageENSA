import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Avatar, Badge, Button, Card, Group, SimpleGrid, Stack, Text, TextInput, Textarea, Title } from '@mantine/core';
import { useForm } from '@mantine/form';
import { IconCalendarEvent, IconEye, IconPencil } from '../ui/icons';
import { Link } from 'react-router-dom';
import { api } from '../lib/api';
import { useAction, useApi } from '../lib/hooks';
import { dateTime, initials } from '../lib/format';
import { useAuth } from '../app/auth';
import { useNotifications } from '../app/notifications';
import { Empty, Field, Loading, Page, PdfPicker } from '../ui';

export function Notifications() {
  const { t } = useTranslation();
  const { items, unreadCount, loading, error, markingId, markingAll, refreshList, markRead, markAllRead } = useNotifications();

  useEffect(() => {
    refreshList();
  }, [refreshList]);

  const hasUnread = unreadCount > 0 || Boolean(items?.some((n) => !n.lue));
  const count = items ? items.filter((n) => !n.lue).length : unreadCount;

  return (
    <Page title={t('account.notificationsTitle')} description={hasUnread ? t('account.unreadCount', { count }) : t('account.upToDate')}
      actions={hasUnread && <Button variant="default" loading={markingAll} onClick={markAllRead}>{t('account.markAllRead')}</Button>}>
      <Loading loading={loading} error={error ?? undefined} hasData={!!items} retry={refreshList}>
        {!items?.length ? <Card><Empty title={t('account.noNotifications')} /></Card> : (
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
                        {t('account.markRead')}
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

const EDITABLE: Record<string, [key: string, labelKey: string, required?: boolean, long?: boolean][]> = {
  ETUDIANT: [['telephone', 'account.phone'], ['competences', 'account.skills', false, true], ['liensProfessionnels', 'account.links', false, true]],
  ENTREPRISE: [['responsable', 'account.manager', true], ['secteur', 'account.sector', true], ['ville', 'account.city', true], ['telephone', 'account.phone'], ['siteWeb', 'account.website'], ['adresse', 'account.address']],
  ENSEIGNANT: [['telephone', 'account.phone'], ['departement', 'account.department'], ['specialite', 'account.specialty']],
  COORDINATEUR: [['telephone', 'account.phone']],
};

export function Account() {
  const { user } = useAuth();
  const { t } = useTranslation();
  const me = useApi('/auth/me');
  const { busy, run } = useAction();
  const [editing, setEditing] = useState(false);
  const role = user!.role;
  const fields = EDITABLE[role];
  const form = useForm<Record<string, string>>({ initialValues: {} });
  const p = me.data;
  const name = user!.raisonSociale || `${user!.prenom} ${user!.nom}`;
  const startEditing = () => {
    form.setValues(Object.fromEntries(fields.map(([k]) => [k, p[k] ?? ''])));
    setEditing(true);
  };
  const fixed: [string, any][] = [[t('login.email'), p?.email]];
  if (role === 'ETUDIANT') {
    fixed.push([t('account.studentNumber'), p?.numeroEtudiant], [t('account.field'), p?.filiereLibelle || p?.filiereCode],
      [t('account.studyYear'), p?.anneeEtude], [t('account.academicYear'), p?.anneeLibelle]);
  }

  return (
    <Page title={t('account.profileTitle')} description={t('account.profileDesc')}
      actions={p && !editing && <Button leftSection={<IconPencil size={16} />} onClick={startEditing}>{t('common.edit')}</Button>}>
      <Loading {...me} hasData={!!p} retry={me.reload}>
        {p && (
          <SimpleGrid cols={{ base: 1, md: 3 }} spacing="lg" style={{ alignItems: 'start' }}>
            <Stack gap="lg">
            <Card padding="xl" ta="center">
              <Stack align="center" gap="sm">
                <div className="halo">
                  <Avatar size={112} radius={999} style={{ background: 'var(--avatar-bg)', color: 'var(--avatar-ink)', fontWeight: 700 }}>{initials(name)}</Avatar>
                </div>
                <Title order={2} fz={22}>{name}</Title>
                <Badge variant="light" size="lg">{t(`roles.${role}`)}{p.filiereCode ? ` · ${p.filiereCode}` : ''}</Badge>
                <Text size="sm" c="dimmed" style={{ overflowWrap: 'anywhere' }}>{p.email}</Text>
              </Stack>
            </Card>
            <Stack gap="lg">
              <Card padding="lg">
                <Title order={3} fz="md" mb={4}>{t('account.myAgendaTitle')}</Title>
                <Text size="sm" c="dimmed" mb="md">{t('account.myAgendaDesc')}</Text>
                <Button component={Link} to="/agenda" variant="light" leftSection={<IconCalendarEvent size={16} />} fullWidth>{t('account.openAgenda')}</Button>
              </Card>
            </Stack>
            </Stack>
            <Stack style={{ gridColumn: 'span 2' }} className="span">
              <Card padding="xl">
                {editing ? (
                  <form onSubmit={form.onSubmit(async (v) => {
                    if (await run(() => api.put(`/auth/profil/${role.toLowerCase()}`, v), t('account.profileUpdated'))) {
                      await me.reload();
                      setEditing(false);
                    }
                  })}>
                    <Stack>
                      <Title order={3} fz="md">{t('account.editInfo')}</Title>
                      {fields.map(([k, labelKey, required, long]) => long
                        ? <Textarea key={k} label={t(labelKey)} autosize minRows={3} {...form.getInputProps(k)} />
                        : <TextInput key={k} label={t(labelKey)} required={required} {...form.getInputProps(k)} />)}
                      <Group justify="flex-end">
                        <Button variant="default" disabled={busy} onClick={() => setEditing(false)}>{t('common.cancel')}</Button>
                        <Button type="submit" loading={busy}>{t('common.save')}</Button>
                      </Group>
                    </Stack>
                  </form>
                ) : (
                  <Stack>
                    <Title order={3} fz="md">{t('account.info')}</Title>
                    <SimpleGrid cols={{ base: 1, sm: 2 }} spacing="lg">
                      {fixed.map(([label, v]) => <Field key={label} label={label}>{v}</Field>)}
                      {fields.map(([k, labelKey]) => <Field key={k} label={t(labelKey)}>{p[k]}</Field>)}
                    </SimpleGrid>
                  </Stack>
                )}
              </Card>
              {role === 'ETUDIANT' && (
                <Card padding="xl">
                  <Title order={3} fz="md">{t('account.cvTitle')}</Title>
                  <Text size="sm" c="dimmed" mb="md">{t('account.cvDesc')}</Text>
                  <Group>
                    <PdfPicker label={t('account.uploadCv')} loading={busy} onPick={async (file) => {
                      const data = new FormData(); data.append('file', file);
                      if (await run(() => api.post('/auth/profil/etudiant/cv', data), t('account.cvSaved'))) me.reload();
                    }} />
                    {p.cvDisponible ? (
                      <Button variant="default" leftSection={<IconEye size={16} />}
                        onClick={() => run(() => api.download('/auth/profil/etudiant/cv/preview', 'mon-cv.pdf'))}>{t('common.preview')}</Button>
                    ) : (
                      <Text size="sm" c="dimmed">{t('account.noCv')}</Text>
                    )}
                  </Group>
                </Card>
              )}
            </Stack>
          </SimpleGrid>
        )}
      </Loading>
    </Page>
  );
}
