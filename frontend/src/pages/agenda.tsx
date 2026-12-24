import { useEffect, useState } from 'react';
import { Badge, Button, Card, Group, SegmentedControl, Stack, Text, Title } from '@mantine/core';
import { Link } from 'react-router-dom';
import dayjs from 'dayjs';
import { api, saveFile } from '../lib/api';
import { fullName } from '../lib/format';
import { useAuth, type Role } from '../app/auth';
import { Empty, Loading, Page } from '../ui';
import { IconDownload } from '../ui/icons';

interface Event { at: string; title: string; detail: string; kind: string; to: string; timed?: boolean }

async function load(role: Role): Promise<Event[]> {
  const get = async (path: string): Promise<any> => api.get(path);
  const events: Event[] = [];
  const add = (at: string | undefined, kind: string, title: string, detail: string, to: string, timed = false) => {
    if (at) events.push({ at, kind, title, detail: detail ?? '', to, timed });
  };
  const internships = (list: any[], to: string) => list?.filter((c) => !['REFUSEE', 'ANNULEE'].includes(c.statut)).forEach((c) => {
    const who = role === 'ETUDIANT' ? c.entreprise?.raisonSociale : fullName(c.etudiant);
    add(c.dateDebut, 'Stage', `Début du stage · ${who}`, c.sujet, to);
    add(c.dateFin, 'Stage', `Fin du stage · ${who}`, c.sujet, to);
  });
  const defenses = (list: any[], to: string) => list?.forEach((s) => add(
    s.dateSoutenance && `${s.dateSoutenance}T${s.heureDebut ?? '09:00:00'}`, 'Soutenance',
    `Soutenance · ${fullName(s.convention?.etudiant)}`, s.salle?.nom, to, true));

  if (role === 'ETUDIANT') {
    const [due, applications, conventions] = await Promise.all([get('/etudiant/echeances'), get('/candidatures/etudiant'), get('/conventions/etudiant')]);
    due?.echeances?.forEach((e: any) => add(e.dateEcheance, 'Échéance', e.titre, e.details, '/stage'));
    applications?.filter((c: any) => c.statut === 'ENTRETIEN' && c.entretien).forEach((c: any) =>
      add(c.entretien.dateHeure, 'Entretien', `Entretien · ${c.offre.entreprise.raisonSociale}`, c.entretien.lieuOuLien, '/candidatures', true));
    internships(conventions, '/stage');
    const defense = conventions?.[0] ? await get(`/soutenances/convention/${conventions[0].id}`).catch(() => null) : null;
    if (defense?.id) defenses([defense], '/stage');
  } else if (role === 'ENTREPRISE') {
    const [offers, conventions] = await Promise.all([get('/offres/entreprise'), get('/conventions/entreprise')]);
    offers?.filter((o: any) => o.statut === 'PUBLIEE').forEach((o: any) => add(o.dateLimite, 'Échéance', 'Clôture des candidatures', o.titre, '/'));
    internships(conventions, '/conventions');
  } else if (role === 'ENSEIGNANT') {
    const [conventions, juries] = await Promise.all([get('/conventions/enseignant'), get('/soutenances/enseignant')]);
    internships(conventions, '/');
    defenses(juries, '/jurys');
  } else {
    const [conventions, all, offers] = await Promise.all([get('/conventions/coordinateur'), get('/soutenances'), get('/offres/toutes')]);
    internships(conventions, '/validations?tab=conventions');
    defenses(all, '/soutenances');
    offers?.filter((o: any) => o.statut === 'PUBLIEE').forEach((o: any) => add(o.dateLimite, 'Échéance', 'Clôture des candidatures', `${o.titre} · ${o.entreprise?.raisonSociale ?? ''}`, '/agenda'));
  }
  return events.sort((a, b) => a.at.localeCompare(b.at));
}

/** Calendar file that Google Calendar, Outlook and phone calendars can import. */
function exportCalendar(events: Event[]) {
  const text = (v: string) => v.replace(/\\/g, '\\\\').replace(/[;,]/g, '\\$&').replace(/\r?\n/g, '\\n');
  const stamp = dayjs().format('YYYYMMDDTHHmmss');
  const body = events.map((e, i) => [
    'BEGIN:VEVENT', `UID:${stamp}-${i}@stageensa`, `DTSTAMP:${stamp}`,
    e.timed ? `DTSTART:${dayjs(e.at).format('YYYYMMDDTHHmmss')}` : `DTSTART;VALUE=DATE:${dayjs(e.at).format('YYYYMMDD')}`,
    `SUMMARY:${text(e.title)}`, `DESCRIPTION:${text(e.detail)}`, 'END:VEVENT',
  ].join('\r\n'));
  const url = URL.createObjectURL(new Blob([['BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//StageENSA//FR', ...body, 'END:VCALENDAR'].join('\r\n')], { type: 'text/calendar' }));
  saveFile(url, 'stageensa-agenda.ics');
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export default function Agenda() {
  const { user } = useAuth();
  const [events, setEvents] = useState<Event[]>();
  const [error, setError] = useState<string>();
  const [when, setWhen] = useState('next');
  const reload = () => { setError(undefined); load(user!.role).then(setEvents).catch((e) => setError(e.message)); };
  useEffect(reload, [user]);

  const today = dayjs().startOf('day');
  const upcoming = events?.filter((e) => !dayjs(e.at).isBefore(today)) ?? [];
  const shown = when === 'next' ? upcoming : (events ?? []).filter((e) => dayjs(e.at).isBefore(today)).reverse();
  const months = [...new Set(shown.map((e) => dayjs(e.at).format('MMMM YYYY')))];
  const next = upcoming[0];

  return (
    <Page title="Agenda" description="Entretiens, échéances, stages et soutenances réunis."
      actions={<>
        <SegmentedControl value={when} onChange={setWhen} data={[{ value: 'next', label: 'À venir' }, { value: 'past', label: 'Passés' }]} />
        <Button variant="default" leftSection={<IconDownload size={16} />} disabled={!upcoming.length} onClick={() => exportCalendar(upcoming)}>Ajouter à mon calendrier</Button>
      </>}
      stats={[
        { label: 'À venir', value: events && upcoming.length },
        { label: 'Dans les 30 jours', value: events && upcoming.filter((e) => dayjs(e.at).diff(today, 'day') <= 30).length },
        { label: 'Prochain', value: next ? dayjs(next.at).format('D MMM') : '—', hint: next?.title },
        { label: 'Passés', value: events && events.length - upcoming.length },
      ]}>
      <Loading loading={!events} hasData={!!events} error={error} retry={reload}>
        {!shown.length ? <Card><Empty title="Rien à afficher" hint="Les dates apparaissent ici dès qu'un entretien, un stage ou une soutenance est planifié." /></Card> : months.map((month) => (
          <Stack key={month} gap="sm">
            <Title order={2} fz="md" tt="capitalize">{month}</Title>
            {shown.filter((e) => dayjs(e.at).format('MMMM YYYY') === month).map((e, i) => (
              <div key={`${e.at}-${i}`} className="agenda">
                <div className="day"><b>{dayjs(e.at).format('D')}</b><span>{dayjs(e.at).format('ddd')}</span>{e.timed && <em>{dayjs(e.at).format('HH:mm')}</em>}</div>
                <Card component={Link} to={e.to} className="lift" padding="md">
                  <Group justify="space-between" wrap="nowrap" align="flex-start">
                    <div style={{ minWidth: 0 }}><Text fw={600}>{e.title}</Text><Text size="sm" c="dimmed">{e.detail}</Text></div>
                    <Badge variant="light" style={{ flexShrink: 0 }}>{e.kind}</Badge>
                  </Group>
                </Card>
              </div>
            ))}
          </Stack>
        ))}
      </Loading>
    </Page>
  );
}
