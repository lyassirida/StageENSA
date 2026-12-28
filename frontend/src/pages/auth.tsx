import { useState, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import {
  Alert, Anchor, Button, Card, Group, PasswordInput, SegmentedControl, Select, SimpleGrid, Stack, Text, TextInput, ThemeIcon, Title,
} from '@mantine/core';
import { useForm } from '@mantine/form';
import { IconAlertCircle, IconCircleCheck, IconSchool } from '../ui/icons';
import { AppearanceControls } from '../ui/controls';
import { api } from '../lib/api';
import { useApi } from '../lib/hooks';

function Frame({ title, subtitle, width = 420, children }: { title: string; subtitle: string; width?: number; children: ReactNode }) {
  return (
    <div className="auth-grid" style={{ position: 'relative' }}>
      <div style={{ position: 'fixed', top: 18, insetInlineEnd: 20, zIndex: 10 }}>
        <AppearanceControls variant="app" />
      </div>
      <Stack w="100%" maw={width} gap="lg">
        <Stack align="center" gap={8}>
          <ThemeIcon size={60} radius={20} variant="light"><IconSchool size={32} /></ThemeIcon>
          <Title order={1} fz={30} ta="center" className="grad-text" mt="xs">{title}</Title>
          <Text c="dimmed" ta="center">{subtitle}</Text>
        </Stack>
        <Card padding="xl">{children}</Card>
      </Stack>
    </div>
  );
}

const Failure = ({ message }: { message: string }) =>
  message ? <Alert color="red" icon={<IconAlertCircle size={18} />} role="alert">{message}</Alert> : null;

export function Register() {
  const { t } = useTranslation();
  const [kind, setKind] = useState('etudiant');
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);
  const refs = useApi('/public/referentiels');
  const form = useForm({
    initialValues: {
      email: '', password: '', nom: '', prenom: '', telephone: '', numeroEtudiant: '', filiereId: '', anneeEtude: '',
      raisonSociale: '', secteur: '', ville: '', responsable: '', adresse: '', siteWeb: '',
    },
  });
  const f = (n: keyof typeof form.values) => form.getInputProps(n);

  if (done) return (
    <Frame title={t('register.doneTitle')} subtitle={t('register.subtitle')}>
      <Stack align="center">
        <ThemeIcon size={48} radius="xl" color="teal" variant="light"><IconCircleCheck /></ThemeIcon>
        <Text ta="center">{kind === 'etudiant' ? t('register.doneStudent') : t('register.doneCompany')}</Text>
        <Button component={Link} to="/login" fullWidth>{t('register.loginLink')}</Button>
      </Stack>
    </Frame>
  );

  return (
    <Frame title={t('register.title')} subtitle={t('register.subtitle')} width={600}>
      <form onSubmit={form.onSubmit(async (v) => {
        setBusy(true); setError('');
        const body = kind === 'etudiant'
          ? { ...v, filiereId: Number(v.filiereId), anneeEtude: Number(v.anneeEtude) }
          : { ...v, nom: v.nom || v.raisonSociale };
        try { await api.post(`/auth/register/${kind}`, body); setDone(true); }
        catch (e) { setError((e as Error).message); }
        setBusy(false);
      })}>
        <Stack>
          <SegmentedControl fullWidth value={kind} onChange={setKind}
            data={[{ value: 'etudiant', label: t('register.student') }, { value: 'entreprise', label: t('register.company') }]} />
          <Failure message={error} />
          <SimpleGrid cols={{ base: 1, sm: 2 }}>
            {kind === 'etudiant' ? (
              <>
                <TextInput label={t('register.firstName')} required {...f('prenom')} />
                <TextInput label={t('register.lastName')} required {...f('nom')} />
                <TextInput label={t('register.studentNumber')} required {...f('numeroEtudiant')} />
                <TextInput label={t('register.phone')} {...f('telephone')} />
                <Select label={t('register.field')} required data={(refs.data?.filieres ?? []).map((x: any) => ({ value: String(x.id), label: `${x.code} · ${x.libelle}` }))} {...f('filiereId')} />
                <Select label={t('register.studyYear')} required data={[1, 2, 3, 4, 5].map((n) => ({ value: String(n), label: String(n) }))} {...f('anneeEtude')} />
              </>
            ) : (
              <>
                <TextInput label={t('register.companyName')} required {...f('raisonSociale')} />
                <TextInput label={t('register.sector')} required {...f('secteur')} />
                <TextInput label={t('register.city')} required {...f('ville')} />
                <TextInput label={t('register.manager')} required {...f('responsable')} />
                <TextInput label={t('register.phone')} {...f('telephone')} />
                <TextInput label={t('register.website')} {...f('siteWeb')} />
                <TextInput label={t('register.address')} {...f('adresse')} />
              </>
            )}
            <TextInput label={t('register.email')} type="email" required {...f('email')} />
            <PasswordInput label={t('register.password')} autoComplete="new-password" required {...f('password')} />
          </SimpleGrid>
          <Group justify="space-between" mt="xs">
            <Anchor component={Link} to="/login" size="sm">{t('register.alreadyRegistered')} {t('register.loginLink')}</Anchor>
            <Button type="submit" loading={busy}>{t('register.submit')}</Button>
          </Group>
        </Stack>
      </form>
    </Frame>
  );
}
