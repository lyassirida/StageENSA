import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Badge, Button, Card, Group, SegmentedControl, Stack, Text, Title } from '@mantine/core';
import { Link } from 'react-router-dom';
import dayjs from 'dayjs';
import { api, saveFile } from '../lib/api';
import { fullName, parseDate } from '../lib/format';
import { useAuth, type Role } from '../app/auth';
import { Empty, Loading, Page } from '../ui';
import { IconDownload } from '../ui/icons';

interface Event { at: string; title: string; detail: string; kind: string; to: string; timed?: boolean }

async function load(role: Role): Promise<Event[]> {
  const get = async (path: string): Promise<any> => api.get(path);
  const events: Event[] = [];
  const add = (at: any, kind: string, title: string, detail: string, to: string, timed = false) => {
    const d = parseDate(at);
    if (d) events.push({ at: d.toISOString(), kind, title, detail: detail ?? '', to, timed });
  };
  const internships = (list: any[], to: string) => list?.filter((c) => !['REFUSEE', 'ANNULEE'].includes(c.statut)).forEach((c) => {
    const who = role === 'ETUDIANT' ? c.entreprise?.raisonSociale : fullName(c.etudiant);
    add(c.dateDebut, 'Stage', `Début du stage · ${who}`, c.sujet, to);
    add(c.dateFin, 'Stage', `Fin du stage · ${who}`, c.sujet, to);
  });
  const defenses = (list: any[], to: string) => list?.forEach((s) => {
    const d = parseDate(s.dateSoutenance);
    if (!d) return;
    const [h, m] = String(s.heureDebut ?? '09:00').split(':').map(Number);
    add(d.hour(h || 9).minute(m || 0).second(0).toISOString(), 'Soutenance',
      `Soutenance · ${fullName(s.convention?.etudiant)}`, s.salle?.nom, to, true);
  });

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
  const [all, setAll] = useState(false);
  const [view, setView] = useState('liste');
  const [cal, setCal] = useState(() => dayjs().startOf('month'));
  const { t } = useTranslation();
  const [sel, setSel] = useState<string | null>(null);
  const reload = () => { setError(undefined); load(user!.role).then(setEvents).catch((e) => setError(e.message)); };
  useEffect(reload, [user]);

  const today = dayjs().startOf('day');
  const upcoming = events?.filter((e) => !dayjs(e.at).isBefore(today)) ?? [];
  const full = when === 'next' ? upcoming : (events ?? []).filter((e) => dayjs(e.at).isBefore(today)).reverse();
  const PREVIEW = 8;
  const shown = when === 'next' && !all ? full.slice(0, PREVIEW) : full;
  const months = [...new Set(shown.map((e) => dayjs(e.at).format('MMMM YYYY')))];
  const next = upcoming[0];

  // Calendar view: a month grid over every event, clickable days.
  const calStart = cal.subtract((cal.day() + 6) % 7, 'day');
  const cells = Array.from({ length: 42 }, (_, i) => calStart.add(i, 'day'));
  const evOf = (d: dayjs.Dayjs) => (events ?? []).filter((e) => dayjs(e.at).isSame(d, 'day'));
  const selDay = sel ? dayjs(sel) : null;
  const selEvents = selDay ? evOf(selDay) : [];

  return (
    <Page title={t('agenda.title')} description="Entretiens, échéances, stages et soutenances réunis."
      actions={<>
        <SegmentedControl value={view} onChange={(v) => { setView(v); if (v === 'calendrier' && next) setCal(dayjs(next.at).startOf('month')); }} data={[{ value: 'liste', label: 'Liste' }, { value: 'calendrier', label: 'Calendrier' }]} />
        <SegmentedControl value={when} onChange={(v) => { setWhen(v); setAll(false); }} data={[{ value: 'next', label: 'À venir' }, { value: 'past', label: 'Passés' }]} />
        <Button variant="default" leftSection={<IconDownload size={16} />} disabled={!upcoming.length} onClick={() => exportCalendar(upcoming)}>Ajouter à mon calendrier</Button>
      </>}
      stats={[
        { label: 'À venir', value: events && upcoming.length },
        { label: 'Dans les 30 jours', value: events && upcoming.filter((e) => dayjs(e.at).diff(today, 'day') <= 30).length },
        { label: 'Prochain', value: next ? dayjs(next.at).format('D MMM') : '—', hint: next?.title },
        { label: 'Passés', value: events && events.length - upcoming.length },
      ]}>
      <Loading loading={!events} hasData={!!events} error={error} retry={reload}>
        {view === 'calendrier' ? (
          <div>
            <div className="cal-nav">
              <button type="button" aria-label="Mois précédent" onClick={() => { setCal(cal.subtract(1, 'month')); setSel(null); }}>‹</button>
              <span className="cal-title">{cal.format('MMMM YYYY')}</span>
              <button type="button" aria-label="Mois suivant" onClick={() => { setCal(cal.add(1, 'month')); setSel(null); }}>›</button>
            </div>
            <div className="cal-grid">
              {['Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam', 'Dim'].map((d) => <div key={d} className="cal-dow">{d}</div>)}
              {cells.map((c) => {
                const evs = evOf(c);
                const key = c.format('YYYY-MM-DD');
                return (
                  <button key={key} type="button" onClick={() => setSel(key)}
                    className={`cal-cell${c.month() !== cal.month() ? ' out' : ''}${c.isSame(today, 'day') ? ' today' : ''}${sel === key ? ' sel' : ''}${evs.length ? ' has-ev' : ''}`}>
                    <span className="cal-num">{c.format('D')}</span>
                    {evs.slice(0, 2).map((e, i) => <span key={i} className="cal-ev">{e.title}</span>)}
                    {evs.length > 2 && <span className="cal-more">+{evs.length - 2} de plus</span>}
                  </button>
                );
              })}
            </div>
            {selEvents.length ? (
              <Stack gap="sm" mt="lg">
                <Title order={3} fz="md" tt="capitalize">{selDay?.format('dddd D MMMM YYYY')}</Title>
                {selEvents.map((e, i) => (
                  <Card key={i} component={Link} to={e.to} className="lift" padding="md">
                    <Group justify="space-between" wrap="nowrap" align="flex-start">
                      <div style={{ minWidth: 0 }}><Text fw={600}>{e.title}</Text><Text size="sm" c="dimmed">{e.detail}</Text></div>
                      <Badge variant="light" style={{ flexShrink: 0 }}>{e.kind}</Badge>
                    </Group>
                  </Card>
                ))}
              </Stack>
            ) : (
              <Text size="sm" c="dimmed" ta="center" mt="lg">{selDay ? 'Aucun événement ce jour-là.' : 'Cliquez sur un jour pour voir ses événements.'}</Text>
            )}
          </div>
        ) : !shown.length ? <Card><Empty title="Rien à afficher" hint="Les dates apparaissent ici dès qu'un entretien, un stage ou une soutenance est planifié." /></Card> : months.map((month) => (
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
        {view === 'liste' && when === 'next' && full.length > PREVIEW && (
          <Group justify="center" mt="md">
            <Button variant="default" onClick={() => setAll((v) => !v)}>{all ? 'Voir moins' : `Voir tout (${full.length})`}</Button>
          </Group>
        )}
      </Loading>
    </Page>
  );
}
