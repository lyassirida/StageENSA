import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ActionIcon, Avatar, Badge, Button, Card, FileButton, Group, Loader, Stack, Text, Textarea, TextInput } from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconCheck, IconDownload, IconMail, IconPaperclip, IconSearch, IconSend, IconX } from '../ui/icons';
import { api } from '../lib/api';
import { dateTime, initials } from '../lib/format';
import { useAuth } from '../app/auth';
import { useMessages } from '../app/messages';
import { Empty, Page } from '../ui';

interface Conversation {
  correspondantId: number;
  nomComplet: string;
  role: string;
  relation: string;
  email: string;
  dernierMessage: string | null;
  dateDernierMessage: string | null;
  nonLus: number;
}

interface MessageItem {
  id: number;
  expediteurId: number;
  expediteurNom: string;
  expediteurRole: string;
  destinataireId: number;
  contenu: string;
  pieceJointeDisponible: boolean;
  pieceJointeNom: string | null;
  pieceJointeType: string | null;
  pieceJointeTaille: number | null;
  lu: boolean;
  dateEnvoi: string;
}

function formatSize(bytes?: number | null): string {
  if (!bytes) return '';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export function Messages() {
  const { user } = useAuth();
  const { t } = useTranslation();
  const { refreshUnreadMessages } = useMessages();

  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [loadingList, setLoadingList] = useState(true);
  const [listError, setListError] = useState('');
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState<number | null>(null);

  const [messages, setMessages] = useState<MessageItem[]>([]);
  const [loadingChat, setLoadingChat] = useState(false);
  const [draft, setDraft] = useState('');
  const [file, setFile] = useState<File | null>(null);
  const [sending, setSending] = useState(false);

  const endRef = useRef<HTMLDivElement>(null);
  const listInFlight = useRef(false);
  const chatInFlight = useRef(false);

  const loadConversations = useCallback(async (initial = false) => {
    if (listInFlight.current) return;
    listInFlight.current = true;
    if (initial) setLoadingList(true);
    try {
      const data = await api.get<Conversation[]>('/messages/conversations');
      const list = Array.isArray(data) ? data : [];
      setConversations(list);
      setListError('');
      setSelectedId((prev) => (prev && list.some((c) => c.correspondantId === prev) ? prev : list[0]?.correspondantId ?? null));
    } catch (err) {
      setListError((err as Error).message || t('common.errorGeneric'));
    } finally {
      setLoadingList(false);
      listInFlight.current = false;
    }
  }, [t]);

  const loadConversation = useCallback(async (peerId: number, initial = false) => {
    if (chatInFlight.current) return;
    chatInFlight.current = true;
    if (initial) setLoadingChat(true);
    try {
      const data = await api.get<MessageItem[]>(`/messages/avec/${peerId}`);
      const list = Array.isArray(data) ? data : [];
      setMessages(list);
      const hasUnreadFromPeer = list.some((m) => m.expediteurId === peerId && !m.lu);
      if (hasUnreadFromPeer) {
        await api.post(`/messages/avec/${peerId}/lire`);
        setMessages((prev) => prev.map((m) => (m.expediteurId === peerId ? { ...m, lu: true } : m)));
        setConversations((prev) => prev.map((c) => (c.correspondantId === peerId ? { ...c, nonLus: 0 } : c)));
        refreshUnreadMessages();
      }
    } catch (err) {
      notifications.show({ color: 'red', message: (err as Error).message || t('common.errorGeneric') });
    } finally {
      setLoadingChat(false);
      chatInFlight.current = false;
    }
  }, [refreshUnreadMessages, t]);

  useEffect(() => {
    loadConversations(true);
    const id = window.setInterval(() => loadConversations(false), 6000);
    return () => window.clearInterval(id);
  }, [loadConversations]);

  useEffect(() => {
    if (!selectedId) {
      setMessages([]);
      return;
    }
    loadConversation(selectedId, true);
    const id = window.setInterval(() => loadConversation(selectedId, false), 4000);
    return () => window.clearInterval(id);
  }, [selectedId, loadConversation]);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages.length, selectedId]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return conversations;
    return conversations.filter((c) =>
      `${c.nomComplet} ${c.email} ${c.relation}`.toLowerCase().includes(q),
    );
  }, [conversations, search]);

  const activePeer = conversations.find((c) => c.correspondantId === selectedId) ?? null;

  const send = async () => {
    if (!selectedId || sending) return;
    const text = draft.trim();
    if (!text && !file) return;
    setSending(true);
    try {
      const fd = new FormData();
      fd.append('contenu', text);
      if (file) fd.append('file', file);
      const sent = await api.post<MessageItem>(`/messages/avec/${selectedId}`, fd);
      setMessages((prev) => [...prev, sent]);
      setDraft('');
      setFile(null);
      setConversations((prev) =>
        prev.map((c) =>
          c.correspondantId === selectedId
            ? { ...c, dernierMessage: sent.contenu || sent.pieceJointeNom, dateDernierMessage: sent.dateEnvoi }
            : c,
        ),
      );
      refreshUnreadMessages();
    } catch (err) {
      notifications.show({ color: 'red', message: (err as Error).message || t('common.errorGeneric') });
    } finally {
      setSending(false);
    }
  };

  return (
    <Page title={t('messages.title')} description={t('messages.subtitle')}>
      {listError ? (
        <Card><Empty title={t('common.errorGeneric')} hint={listError} action={<Button variant="default" onClick={() => loadConversations(true)}>{t('common.reset')}</Button>} /></Card>
      ) : loadingList ? (
        <Card py={64}><Group justify="center"><Loader /></Group></Card>
      ) : conversations.length === 0 ? (
        <Card><Empty title={t('messages.noContacts')} hint={t('messages.noContactsHint')} /></Card>
      ) : (
        <div className="msg-shell">
          <Card padding={0} className="msg-list-card">
            <div className="msg-list-head">
              <TextInput
                placeholder={t('messages.searchPlaceholder')}
                leftSection={<IconSearch size={15} />}
                value={search}
                onChange={(e) => setSearch(e.currentTarget.value)}
              />
            </div>
            <div className="msg-list-scroll">
              {filtered.length === 0 ? (
                <Text size="sm" c="dimmed" ta="center" p="lg">{t('messages.noResults')}</Text>
              ) : filtered.map((c) => {
                const active = c.correspondantId === selectedId;
                return (
                  <button
                    key={c.correspondantId}
                    type="button"
                    className={`msg-conv-item${active ? ' active' : ''}`}
                    onClick={() => setSelectedId(c.correspondantId)}
                  >
                    <Avatar radius="xl" size={40} variant="light" color="marine">{initials(c.nomComplet)}</Avatar>
                    <div className="msg-conv-meta">
                      <Group justify="space-between" wrap="nowrap" gap={6}>
                        <Text size="sm" fw={650} truncate>{c.nomComplet}</Text>
                        {c.nonLus > 0 && <Badge size="xs" circle color="red">{c.nonLus}</Badge>}
                      </Group>
                      <Group gap={6} wrap="nowrap">
                        <Badge size="xs" variant="light">{t(`messages.relations.${c.relation}`, { defaultValue: c.relation })}</Badge>
                        {c.dateDernierMessage && (
                          <Text size="xs" c="dimmed" truncate>{dateTime(c.dateDernierMessage)}</Text>
                        )}
                      </Group>
                      <Text size="xs" c="dimmed" truncate mt={2}>
                        {c.dernierMessage || t('messages.startConversation')}
                      </Text>
                    </div>
                  </button>
                );
              })}
            </div>
          </Card>

          <Card padding={0} className="msg-chat-card">
            {!activePeer ? (
              <Empty title={t('messages.selectConversation')} />
            ) : (
              <>
                <div className="msg-chat-head">
                  <Group gap="sm" wrap="nowrap">
                    <Avatar radius="xl" size={40} variant="light" color="marine">{initials(activePeer.nomComplet)}</Avatar>
                    <div>
                      <Text fw={650} size="sm">{activePeer.nomComplet}</Text>
                      <Group gap={6}>
                        <Badge size="xs" variant="light">{t(`messages.relations.${activePeer.relation}`, { defaultValue: activePeer.relation })}</Badge>
                        <Text size="xs" c="dimmed">{activePeer.email}</Text>
                      </Group>
                    </div>
                  </Group>
                </div>

                <div className="msg-chat-body">
                  {loadingChat ? (
                    <Group justify="center" py={48}><Loader size="sm" /></Group>
                  ) : messages.length === 0 ? (
                    <Stack align="center" py={48} gap={6}>
                      <IconMail size={28} opacity={0.45} />
                      <Text size="sm" c="dimmed">{t('messages.emptyChat')}</Text>
                    </Stack>
                  ) : messages.map((m) => {
                    const mine = m.expediteurId === user!.id;
                    return (
                      <div key={m.id} className={`msg-bubble-row${mine ? ' mine' : ''}`}>
                        <div className={`msg-bubble${mine ? ' mine' : ''}`}>
                          {!mine && <Text size="xs" fw={650} mb={2} c="dimmed">{m.expediteurNom}</Text>}
                          {m.contenu && <Text size="sm" style={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{m.contenu}</Text>}
                          {m.pieceJointeDisponible && (
                            <Button
                              variant={mine ? 'white' : 'light'}
                              size="compact-xs"
                              mt={m.contenu ? 8 : 0}
                              leftSection={<IconDownload size={13} />}
                              onClick={() => api.download(`/messages/${m.id}/piece-jointe`, m.pieceJointeNom || 'attachment')}
                            >
                              {m.pieceJointeNom} {formatSize(m.pieceJointeTaille) ? `(${formatSize(m.pieceJointeTaille)})` : ''}
                            </Button>
                          )}
                          <Group justify="flex-end" gap={4} mt={4}>
                            <Text size="10px" opacity={0.75}>{dateTime(m.dateEnvoi)}</Text>
                            {mine && (
                              <span title={m.lu ? t('messages.read') : t('messages.sent')} style={{ display: 'inline-flex', alignItems: 'center', opacity: m.lu ? 1 : 0.6 }}>
                                <IconCheck size={12} />
                                {m.lu && <IconCheck size={12} style={{ marginInlineStart: -6 }} />}
                              </span>
                            )}
                          </Group>
                        </div>
                      </div>
                    );
                  })}
                  <div ref={endRef} />
                </div>

                <div className="msg-chat-foot">
                  {file && (
                    <Group gap={6} mb={8}>
                      <Badge variant="light" rightSection={
                        <ActionIcon size="xs" variant="transparent" onClick={() => setFile(null)} aria-label={t('common.close')}>
                          <IconX size={12} />
                        </ActionIcon>
                      }>
                        {file.name} ({formatSize(file.size)})
                      </Badge>
                    </Group>
                  )}
                  <Group gap="xs" align="flex-end" wrap="nowrap">
                    <FileButton onChange={setFile} accept=".pdf,.png,.jpg,.jpeg,.txt,.doc,.docx,.xls,.xlsx">
                      {(props) => (
                        <ActionIcon {...props} variant="default" size={38} radius="md" aria-label={t('messages.attachFile')}>
                          <IconPaperclip size={17} />
                        </ActionIcon>
                      )}
                    </FileButton>
                    <Textarea
                      style={{ flex: 1 }}
                      autosize
                      minRows={1}
                      maxRows={4}
                      placeholder={t('messages.placeholder')}
                      value={draft}
                      onChange={(e) => setDraft(e.currentTarget.value)}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter' && !e.shiftKey) {
                          e.preventDefault();
                          send();
                        }
                      }}
                    />
                    <ActionIcon
                      variant="filled"
                      size={38}
                      radius="md"
                      loading={sending}
                      disabled={!draft.trim() && !file}
                      onClick={send}
                      aria-label={t('messages.send')}
                    >
                      <IconSend size={17} className="flip-rtl" />
                    </ActionIcon>
                  </Group>
                </div>
              </>
            )}
          </Card>
        </div>
      )}
    </Page>
  );
}
