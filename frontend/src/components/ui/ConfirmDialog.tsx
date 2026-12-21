import React, { useEffect, useState } from 'react';
import { Modal } from './Modal';

interface ConfirmDialogProps {
  open: boolean;
  title: string;
  description: string;
  confirmLabel?: string;
  cancelLabel?: string;
  tone?: 'danger' | 'primary';
  loading?: boolean;
  requireReason?: boolean;
  reasonLabel?: string;
  reasonPlaceholder?: string;
  onCancel: () => void;
  onConfirm: (reason?: string) => void;
}

export const ConfirmDialog: React.FC<ConfirmDialogProps> = ({
  open,
  title,
  description,
  confirmLabel = 'Confirmer',
  cancelLabel = 'Annuler',
  tone = 'danger',
  loading = false,
  requireReason = false,
  reasonLabel = 'Motif obligatoire',
  reasonPlaceholder = 'Précisez le motif...',
  onCancel,
  onConfirm,
}) => {
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    if (open) {
      setReason('');
      setError('');
    }
  }, [open]);

  const handleConfirm = () => {
    if (requireReason && !reason.trim()) {
      setError('Veuillez saisir un motif avant de confirmer.');
      return;
    }
    onConfirm(requireReason ? reason.trim() : undefined);
  };

  return (
    <Modal
      open={open}
      onClose={loading ? () => {} : onCancel}
      title={title}
      size="sm"
      footer={
        <>
          <button type="button" className="btn btn-outline btn-sm" disabled={loading} onClick={onCancel}>
            {cancelLabel}
          </button>
          <button
            type="button"
            className={`btn btn-sm ${tone === 'danger' ? 'btn-danger' : 'btn-primary'}`}
            disabled={loading}
            onClick={handleConfirm}
          >
            {loading ? 'Traitement...' : confirmLabel}
          </button>
        </>
      }
    >
      <p style={{ fontSize: '0.86rem', color: 'var(--ink-secondary)', lineHeight: 1.55 }}>
        {description}
      </p>
      {requireReason && (
        <div className="form-group" style={{ marginTop: '1rem', marginBottom: 0 }}>
          <label className="form-label">{reasonLabel}</label>
          <textarea
            className="textarea"
            rows={3}
            placeholder={reasonPlaceholder}
            value={reason}
            onChange={(e) => {
              setReason(e.target.value);
              if (error) setError('');
            }}
          />
          {error && (
            <div style={{ color: 'var(--danger-text)', fontSize: '0.78rem', marginTop: '0.35rem' }}>
              {error}
            </div>
          )}
        </div>
      )}
    </Modal>
  );
};
