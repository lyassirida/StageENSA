import { useEffect, useState } from 'react';
import { Button, Group, Modal, Stack, Text } from '@mantine/core';
import { IconDownload, IconExternalLink } from './icons';
import { saveFile } from '../lib/api';

/** In-app PDF reader. api.download() sends every PDF here instead of saving it straight away. */
export function PdfViewer() {
  const [doc, setDoc] = useState<{ url: string; name: string; empty?: boolean } | null>(null);

  useEffect(() => {
    const open = (e: Event) => {
      const { blob, name, empty } = (e as CustomEvent<{ blob: Blob; name: string; empty?: boolean }>).detail;
      setDoc({ url: URL.createObjectURL(blob), name, empty });
    };
    window.addEventListener('stage:pdf', open);
    return () => window.removeEventListener('stage:pdf', open);
  }, []);
  useEffect(() => () => { if (doc) URL.revokeObjectURL(doc.url); }, [doc]);

  // Some phone browsers cannot display a PDF inside a page.
  const inline = navigator.pdfViewerEnabled !== false;

  return (
    <Modal opened={!!doc} onClose={() => setDoc(null)} title={doc?.name} size="min(1000px, 96vw)" centered zIndex={400}>
      {doc?.empty && (
        <Stack align="center" gap={6} py={56}>
          <Text fw={600}>Aucun document à afficher</Text>
          <Text size="sm" c="dimmed" ta="center" maw={420}>
            {doc.name.startsWith('convention-signee') ? "Il n'y a pas de convention signée : le fichier enregistré est vide." : 'Le fichier enregistré est vide.'}
          </Text>
        </Stack>
      )}
      {doc && !doc.empty && (
        <Stack gap="sm">
          <Group justify="flex-end" gap="xs">
            <Button variant="default" size="xs" component="a" href={doc.url} target="_blank" rel="noreferrer" leftSection={<IconExternalLink size={15} />}>Ouvrir dans un onglet</Button>
            <Button size="xs" leftSection={<IconDownload size={15} />} onClick={() => saveFile(doc.url, doc.name)}>Télécharger</Button>
          </Group>
          {inline
            ? <iframe className="pdf-frame" src={doc.url} title={doc.name} />
            : <Text c="dimmed" ta="center" py={60}>Ce navigateur ne peut pas afficher le PDF ici. Ouvrez-le dans un onglet ou téléchargez-le.</Text>}
        </Stack>
      )}
    </Modal>
  );
}
