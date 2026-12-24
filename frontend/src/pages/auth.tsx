import { useState, type ReactNode } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Alert, Anchor, Button, Card, Group, PasswordInput, SegmentedControl, Select, SimpleGrid, Stack, Text, TextInput, ThemeIcon, Title,
} from '@mantine/core';
import { useForm } from '@mantine/form';
import { IconAlertCircle, IconCircleCheck, IconSchool } from '../ui/icons';
import { api } from '../lib/api';
import { useApi } from '../lib/hooks';
import { useAuth } from '../app/auth';

function Frame({ title, subtitle, width = 420, children }: { title: string; subtitle: string; width?: number; children: ReactNode }) {
  return (
    <div className="auth-grid">
      <Stack w="100%" maw={width} gap="lg">
        <Stack align="center" gap={8}>
          <ThemeIcon size={60} radius={20} variant="gradient" gradient={{ from: '#8272f4', to: '#4ecbdc', deg: 135 }}><IconSchool size={32} /></ThemeIcon>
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

export function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const form = useForm({ initialValues: { email: '', password: '' } });

  return (
    <Frame title="Connexion à StageENSA" subtitle="La gestion des stages de l'ENSA Khouribga">
      <form onSubmit={form.onSubmit(async ({ email, password }) => {
        setBusy(true); setError('');
        try { await login(email.trim(), password); navigate('/'); }
        catch (e) { setError((e as Error).message); setBusy(false); }
      })}>
        <Stack>
          <Failure message={error} />
          <TextInput label="Adresse e-mail" type="email" autoComplete="email" required {...form.getInputProps('email')} />
          <PasswordInput label="Mot de passe" autoComplete="current-password" required {...form.getInputProps('password')} />
          <Button type="submit" loading={busy} fullWidth mt="xs">Se connecter</Button>
          <Text size="sm" c="dimmed" ta="center">
            Pas encore de compte ? <Anchor component={Link} to="/register">Créer un compte</Anchor>
          </Text>
        </Stack>
      </form>
    </Frame>
  );
}

export function Register() {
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
    <Frame title="Inscription enregistrée" subtitle="Encore une étape avant de commencer">
      <Stack align="center">
        <ThemeIcon size={48} radius="xl" color="teal" variant="light"><IconCircleCheck /></ThemeIcon>
        <Text ta="center">Votre compte doit être validé par un coordinateur. Vous pourrez ensuite vous connecter.</Text>
        <Button component={Link} to="/login" fullWidth>Retour à la connexion</Button>
      </Stack>
    </Frame>
  );

  return (
    <Frame title="Créer un compte" subtitle="Étudiant ou entreprise d'accueil" width={600}>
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
            data={[{ value: 'etudiant', label: 'Étudiant' }, { value: 'entreprise', label: 'Entreprise' }]} />
          <Failure message={error} />
          <SimpleGrid cols={{ base: 1, sm: 2 }}>
            {kind === 'etudiant' ? (
              <>
                <TextInput label="Prénom" required {...f('prenom')} />
                <TextInput label="Nom" required {...f('nom')} />
                <TextInput label="Numéro étudiant" required {...f('numeroEtudiant')} />
                <TextInput label="Téléphone" {...f('telephone')} />
                <Select label="Filière" required data={(refs.data?.filieres ?? []).map((x: any) => ({ value: String(x.id), label: `${x.code} · ${x.libelle}` }))} {...f('filiereId')} />
                <Select label="Année d'étude" required data={[1, 2, 3, 4, 5].map((n) => ({ value: String(n), label: `${n}${n === 1 ? 're' : 'e'} année` }))} {...f('anneeEtude')} />
              </>
            ) : (
              <>
                <TextInput label="Raison sociale" required {...f('raisonSociale')} />
                <TextInput label="Secteur" required {...f('secteur')} />
                <TextInput label="Ville" required {...f('ville')} />
                <TextInput label="Responsable des stages" required {...f('responsable')} />
                <TextInput label="Téléphone" {...f('telephone')} />
                <TextInput label="Site web" {...f('siteWeb')} />
                <TextInput label="Adresse" {...f('adresse')} />
              </>
            )}
            <TextInput label="Adresse e-mail" type="email" required {...f('email')} />
            <PasswordInput label="Mot de passe" autoComplete="new-password" required {...f('password')} />
          </SimpleGrid>
          <Group justify="space-between" mt="xs">
            <Anchor component={Link} to="/login" size="sm">J'ai déjà un compte</Anchor>
            <Button type="submit" loading={busy}>Créer le compte</Button>
          </Group>
        </Stack>
      </form>
    </Frame>
  );
}
