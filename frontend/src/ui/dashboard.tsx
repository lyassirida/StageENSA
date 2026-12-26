import { Anchor, Card, Group, Text, Title } from '@mantine/core';
import { Link } from 'react-router-dom';
import { useApi } from '../lib/hooks';
import { dateTime } from '../lib/format';
import { CountUp } from './fx';

export interface Stat { label: string; value: number | string | undefined; hint?: string }

/** The key figures of a page, in one band. */
export function Stats({ items }: { items: Stat[] }) {
  return (
    <div className="stats">
      {items.map((s) => (
        <div key={s.label} className="stat">
          <Text className="stat-label">{s.label}</Text>
          <Text className="stat-value tnum">{typeof s.value === 'number' ? <CountUp value={s.value} /> : s.value ?? '—'}</Text>
          {s.hint && <Text size="xs" className="stat-hint">{s.hint}</Text>}
        </div>
      ))}
    </div>
  );
}

/** Latest events for the signed-in account, shown at the bottom of each home page. */
export function Activity() {
  const list = useApi<any[]>('/notifications');
  const items = (list.data ?? []).slice(0, 5);
  if (!items.length) return null;
  return (
    <Card padding="lg" className="dash-card">
      <Group justify="space-between" mb="sm">
        <Title order={2} fz="md">Activité récente</Title>
        <Anchor component={Link} to="/notifications" size="sm">Tout voir</Anchor>
      </Group>
      {items.map((n) => (
        <div key={n.id} className={n.lue ? 'feed' : 'feed fresh'}>
          <i />
          <div style={{ minWidth: 0 }}>
            <Text size="sm" fw={600}>{n.titre}</Text>
            <Text size="sm" c="dimmed" lineClamp={1}>{n.message}</Text>
          </div>
          <Text size="xs" c="dimmed" className="feed-date">{dateTime(n.dateCreation)}</Text>
        </div>
      ))}
    </Card>
  );
}
