import { useEffect, useRef, useState, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import {
  Alert, Avatar, Badge, Button, Card, Center, Group, Loader, Stack, Table, Text, Textarea, ThemeIcon, Title, FileButton,
} from '@mantine/core';
import { modals } from '@mantine/modals';
import { IconAlertCircle, IconInbox, IconUpload } from './icons';
import { useLocation } from 'react-router-dom';
import { date, initials, parseDate, STATUS } from '../lib/format';
import { kickerFor } from './fx';
import { Stats, type Stat } from './dashboard';

export function Page({ title, description, actions, stats, children }: {
  title: string; description?: ReactNode; actions?: ReactNode; stats?: Stat[]; children: ReactNode;
}) {
  const { pathname } = useLocation();
  return (
    <Stack gap="xl" maw={1160} mx="auto" className="page">
      <header className="head">
        <div>
          <span className="kicker">{kickerFor(pathname)}</span>
          <Title order={1} fz={{ base: 28, sm: 38 }} lh={1.15} mt={10} className="grad-text">{title}</Title>
          {description && <Text mt={4} c="dimmed">{description}</Text>}
        </div>
        {actions && <Group gap="xs">{actions}</Group>}
      </header>
      {stats && <Stats items={stats} />}
      {children}
    </Stack>
  );
}

export function Loading({ error, loading, hasData, retry, children }: {
  error?: string; loading: boolean; hasData: boolean; retry: () => void; children: ReactNode;
}) {
  if (error) return (
    <Alert color="red" icon={<IconAlertCircle />} title="Chargement impossible">
      <Text size="sm" mb="sm">{error}</Text>
      <Button size="xs" variant="light" color="red" onClick={retry}>Réessayer</Button>
    </Alert>
  );
  if (loading && !hasData) return <Center py={80}><Loader /></Center>;
  return <>{children}</>;
}

export function Empty({ title, hint, action }: { title: string; hint?: string; action?: ReactNode }) {
  return (
    <Stack align="center" gap={6} py={48} px="md">
      <ThemeIcon size={48} radius="xl" variant="light"><IconInbox size={24} /></ThemeIcon>
      <Text fw={600} mt={6}>{title}</Text>
      {hint && <Text size="sm" c="dimmed" ta="center" maw={420}>{hint}</Text>}
      {action}
    </Stack>
  );
}

export function Status({ value }: { value?: string }) {
  const { t } = useTranslation();
  const [fallback, color] = STATUS[value ?? ''] ?? [value ?? '—', 'gray'];
  const label = value ? t(`status.${value}`, { defaultValue: fallback }) : '—';
  return <Badge variant="light" color={color} miw="max-content" style={{ flexShrink: 0 }}>{label}</Badge>;
}

export function Person({ name, sub }: { name: string; sub?: ReactNode }) {
  return (
    <Group gap="sm" wrap="nowrap">
      <Avatar radius={14} size={40} style={{ background: 'var(--avatar-bg)', color: 'var(--avatar-ink)', fontWeight: 700 }}>{initials(name)}</Avatar>
      <div style={{ minWidth: 0 }}>
        <Text size="sm" fw={600}>{name}</Text>
        {sub && <Text size="xs" c="dimmed">{sub}</Text>}
      </div>
    </Group>
  );
}

/** A list of glass rows; becomes stacked cards on phones. */
export function DataTable({ head, rows, empty, minWidth = 640 }: {
  head: string[]; rows: ReactNode[]; empty: ReactNode; minWidth?: number;
}) {
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    ref.current?.querySelectorAll('tbody tr').forEach((tr) =>
      Array.from(tr.children).forEach((td, i) => td.setAttribute('data-label', head[i] ?? '')));
  });
  if (rows.length === 0) return <Card>{empty}</Card>;
  return (
    <div ref={ref} className="rows">
      <div style={{ overflowX: 'auto' }}>
        <Table miw={{ base: 0, sm: minWidth }}>
          <Table.Thead><Table.Tr>{head.map((h, i) => <Table.Th key={i}>{h}</Table.Th>)}</Table.Tr></Table.Thead>
          <Table.Tbody>{rows}</Table.Tbody>
        </Table>
      </div>
    </div>
  );
}

/** How far an internship is between its start and end dates. */
export function Timeline({ start, end }: { start?: string; end?: string }) {
  const sd = parseDate(start), ed = parseDate(end);
  if (!sd || !ed) return null;
  const from = sd.valueOf(), to = ed.valueOf(), now = Date.now();
  const done = Math.max(0, Math.min(100, ((now - from) / (to - from)) * 100));
  const label = now < from ? `Commence dans ${Math.ceil((from - now) / 864e5)} jours` : now > to ? 'Terminé' : `${Math.round(done)} % effectué`;
  return (
    <div style={{ marginTop: 16 }}>
      <div className="meter"><i style={{ width: `${done}%` }} /></div>
      <Group justify="space-between" mt={6}><Text size="xs" c="dimmed">{date(start)}</Text><Text size="xs" fw={600}>{label}</Text><Text size="xs" c="dimmed">{date(end)}</Text></Group>
    </div>
  );
}

export function Field({ label, children }: { label: ReactNode; children: ReactNode }) {
  return (
    <div>
      <Text size="xs" c="dimmed">{label}</Text>
      <Text size="sm" fw={500} component="div" style={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{children || '—'}</Text>
    </div>
  );
}

export const confirm = (title: string, message: string, onConfirm: () => void, danger = false) =>
  modals.openConfirmModal({
    title, children: <Text size="sm">{message}</Text>, onConfirm,
    confirmProps: danger ? { color: 'red' } : undefined,
  });

function Reason({ label, submit }: { label: string; submit: (v: string) => void }) {
  const [value, setValue] = useState('');
  return (
    <form onSubmit={(e) => { e.preventDefault(); if (value.trim()) { modals.closeAll(); submit(value.trim()); } }}>
      <Textarea label={label} autosize minRows={3} required data-autofocus value={value} onChange={(e) => setValue(e.currentTarget.value)} />
      <Group justify="flex-end" mt="md">
        <Button variant="default" onClick={() => modals.closeAll()}>Annuler</Button>
        <Button type="submit" color="red" disabled={!value.trim()}>Refuser</Button>
      </Group>
    </form>
  );
}
export const askReason = (title: string, submit: (v: string) => void) =>
  modals.open({ title, children: <Reason label="Motif du refus" submit={submit} /> });

export function PdfPicker({ label, onPick, loading, disabled }: { label: string; onPick: (f: File) => void; loading?: boolean; disabled?: boolean }) {
  return (
    <FileButton accept="application/pdf" disabled={disabled} onChange={(f) => f && onPick(f)}>
      {(props) => <Button disabled={disabled} {...props} variant="light" loading={loading} leftSection={<IconUpload size={16} />}>{label}</Button>}
    </FileButton>
  );
}
