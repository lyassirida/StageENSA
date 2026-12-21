import React, { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { Download, FileText, X } from 'lucide-react';
import api, { getErrorMessage } from '../../api/client';

interface PdfPreviewModalProps {
  open: boolean;
  title: string;
  subtitle?: string;
  previewUrl: string;
  downloadUrl?: string;
  downloadFilename?: string;
  onClose: () => void;
}

export const PdfPreviewModal: React.FC<PdfPreviewModalProps> = ({
  open,
  title,
  subtitle,
  previewUrl,
  downloadUrl,
  downloadFilename = 'document.pdf',
  onClose,
}) => {
  const [blobUrl, setBlobUrl] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [downloading, setDownloading] = useState(false);
  const activeUrlRef = useRef<string | null>(null);

  const revokeActiveUrl = () => {
    if (activeUrlRef.current) {
      URL.revokeObjectURL(activeUrlRef.current);
      activeUrlRef.current = null;
    }
  };

  useEffect(() => {
    if (!open) {
      revokeActiveUrl();
      setBlobUrl(null);
      setError('');
      setLoading(false);
      return;
    }

    let cancelled = false;
    setLoading(true);
    setError('');
    setBlobUrl(null);

    api.get(previewUrl, { responseType: 'blob' })
      .then((res) => {
        if (cancelled) return;
        const pdfBlob = res.data.type === 'application/pdf'
          ? res.data
          : new Blob([res.data], { type: 'application/pdf' });
        const url = URL.createObjectURL(pdfBlob);
        revokeActiveUrl();
        activeUrlRef.current = url;
        setBlobUrl(url);
      })
      .catch((err) => {
        if (cancelled) return;
        if (err?.response?.status === 401) {
          setError('Votre session a expiré. Veuillez vous reconnecter pour consulter ce document.');
        } else {
          setError(getErrorMessage(err));
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
      revokeActiveUrl();
    };
  }, [open, previewUrl]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  const handleDownload = async () => {
    if (!downloadUrl) return;
    setDownloading(true);
    setError('');
    try {
      const res = await api.get(downloadUrl, { responseType: 'blob' });
      const pdfBlob = res.data.type === 'application/pdf'
        ? res.data
        : new Blob([res.data], { type: 'application/pdf' });
      const url = URL.createObjectURL(pdfBlob);
      const a = document.createElement('a');
      a.href = url;
      a.download = downloadFilename;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    } catch (err: any) {
      if (err?.response?.status === 401) {
        setError('Votre session a expiré. Veuillez vous reconnecter pour télécharger ce document.');
      } else {
        setError(getErrorMessage(err));
      }
    } finally {
      setDownloading(false);
    }
  };

  if (!open) return null;

  return createPortal(
    <div
      className="modal-backdrop"
      role="dialog"
      aria-modal="true"
      aria-label={title}
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div
        className="modal-box"
        style={{
          maxWidth: 960,
          width: '96vw',
          height: '88vh',
          display: 'flex',
          flexDirection: 'column',
          overflow: 'hidden',
        }}
      >
        <div className="modal-header" style={{ flexShrink: 0 }}>
          <div style={{ display: 'flex', gap: '0.65rem', alignItems: 'center', minWidth: 0 }}>
            <FileText size={18} style={{ color: 'var(--accent)', flexShrink: 0 }} />
            <div style={{ minWidth: 0 }}>
              <h3 className="modal-title">{title}</h3>
              {subtitle && <div className="modal-subtitle">{subtitle}</div>}
            </div>
          </div>
          <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexShrink: 0 }}>
            {downloadUrl && (
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={handleDownload}
                disabled={downloading}
              >
                <Download size={14} />
                {downloading ? 'Téléchargement...' : 'Télécharger'}
              </button>
            )}
            <button
              type="button"
              className="btn btn-ghost btn-icon"
              onClick={onClose}
              aria-label="Fermer l'aperçu PDF"
            >
              <X size={16} />
            </button>
          </div>
        </div>

        <div
          style={{
            flex: 1,
            minHeight: 0,
            background: 'var(--bg-inset)',
            border: '1px solid var(--border-hairline)',
            borderRadius: 'var(--radius-md)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            overflow: 'hidden',
          }}
        >
          {loading && (
            <p style={{ color: 'var(--ink-muted)', fontSize: '0.9rem' }}>Chargement du document PDF...</p>
          )}
          {!loading && error && (
            <div className="alert alert-error" style={{ margin: '1rem' }}>{error}</div>
          )}
          {!loading && !error && blobUrl && (
            <iframe
              src={blobUrl}
              title={title}
              style={{ width: '100%', height: '100%', border: 'none' }}
            />
          )}
        </div>
      </div>
    </div>,
    document.body
  );
};
