import React from 'react';

interface TooltipPayloadItem {
  name?: string;
  value?: number | string;
  color?: string;
}

interface ChartTooltipProps {
  active?: boolean;
  label?: string;
  payload?: TooltipPayloadItem[];
  unit?: string;
}

export const ChartTooltip: React.FC<ChartTooltipProps> = ({ active, label, payload, unit = '' }) => {
  if (!active || !payload || payload.length === 0) return null;

  return (
    <div className="chart-tooltip">
      {label && <div className="chart-tooltip-label">{label}</div>}
      {payload.map((entry, idx) => (
        <div key={idx} className="chart-tooltip-row">
          <span className="chart-tooltip-swatch" style={{ background: entry.color || 'var(--accent)' }} />
          <span>{entry.name}:</span>
          <strong className="mono">
            {entry.value}
            {unit}
          </strong>
        </div>
      ))}
    </div>
  );
};
