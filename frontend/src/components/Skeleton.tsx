import React from 'react';

export const DashboardSkeleton: React.FC = () => (
  <div className="page-transition">
    <div className="page-header">
      <div style={{ width: '100%' }}>
        <div className="skeleton skeleton-line" style={{ width: '18%' }} />
        <div className="skeleton skeleton-title" />
      </div>
    </div>
    <div className="kpi-strip">
      {[1, 2, 3].map((i) => (
        <div key={i} className="kpi-cell">
          <div className="skeleton skeleton-line" style={{ width: '48%' }} />
          <div className="skeleton skeleton-kpi" />
        </div>
      ))}
    </div>
    <div className="split-analytics">
      <div className="surface-panel" style={{ height: 280 }}>
        <div className="skeleton skeleton-title" style={{ width: '40%' }} />
        <div className="skeleton" style={{ height: 200, width: '100%' }} />
      </div>
      <div className="surface-panel" style={{ height: 280 }}>
        <div className="skeleton skeleton-title" style={{ width: '50%' }} />
        <div className="skeleton" style={{ height: 200, width: '100%' }} />
      </div>
    </div>
  </div>
);
