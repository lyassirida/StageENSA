import React, { useEffect, useState } from 'react';
import api from '../api/client';

interface NotificationItem {
  id: number;
  titre: string;
  message: string;
  lue: boolean;
  dateCreation: string;
}

export const NotificationsPage: React.FC = () => {
  const [items, setItems] = useState<NotificationItem[]>([]);

  const load = () => api.get<NotificationItem[]>('/notifications').then((r) => setItems(r.data));
  useEffect(() => { load(); }, []);

  const markRead = async (id: number) => {
    await api.post(`/notifications/${id}/lire`);
    load();
  };

  const markAll = async () => {
    await api.post('/notifications/lire-tout');
    load();
  };

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem' }}>
        <h2>Notifications</h2>
        <button className="btn btn-outline btn-sm" onClick={markAll}>Tout marquer comme lu</button>
      </div>
      <div className="grid">
        {items.length === 0 && <div className="card">Aucune notification pour le moment.</div>}
        {items.map((n) => (
          <div key={n.id} className="card" style={{ borderLeft: n.lue ? '3px solid var(--border-strong)' : '3px solid var(--accent)' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <strong>{n.titre}</strong>
              {!n.lue && <button className="btn btn-outline btn-sm" onClick={() => markRead(n.id)}>Marquer lue</button>}
            </div>
            <p style={{ margin: '0.4rem 0', fontSize: '0.9rem' }}>{n.message}</p>
            <small style={{ color: 'var(--text-muted)' }}>{new Date(n.dateCreation).toLocaleString('fr-FR')}</small>
          </div>
        ))}
      </div>
    </div>
  );
};
