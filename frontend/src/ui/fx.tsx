import { useEffect, useState, type ReactNode } from 'react';

/** Small label shown above each page title. */
export function kickerFor(path: string): string {
  const match = ([
    ['/notifications', 'Alertes'], ['/compte', 'Mon compte'], ['/agenda', 'Calendrier'], ['/offres', 'Catalogue'], ['/candidatures', 'Recrutement'],
    ['/stage', 'Mon parcours'], ['/validations', 'À traiter'], ['/soutenances', 'Soutenances'], ['/jurys', 'Évaluation'],
    ['/administration', 'Gestion'], ['/conventions', 'Documents'],
  ] as const).find(([p]) => path.startsWith(p));
  return match?.[1] ?? 'Plateforme Stages & PFE';
}

export function CountUp({ value, suffix = '' }: { value: number; suffix?: string }) {
  const [shown, setShown] = useState(0);
  useEffect(() => {
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) { setShown(value); return; }
    let frame = 0;
    const start = performance.now();
    const tick = (now: number) => {
      const k = Math.min(1, (now - start) / 900);
      setShown(Math.round(value * (1 - (1 - k) ** 3)));
      if (k < 1) frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [value]);
  return <>{shown}{suffix}</>;
}

/** Half-circle gauge that sweeps into place. */
export function Gauge({ value, children }: { value: number; children: ReactNode }) {
  return (
    <div className="gauge">
      <svg viewBox="0 0 220 120" aria-hidden="true">
        <defs><linearGradient id="gauge-g"><stop offset="0" stopColor="var(--a)" /><stop offset="1" stopColor="var(--b)" /></linearGradient></defs>
        <path d="M14 110 A96 96 0 0 1 206 110" fill="none" stroke="rgba(255,255,255,.08)" strokeWidth="18" strokeLinecap="round" />
        <path className="sweep" d="M14 110 A96 96 0 0 1 206 110" fill="none" stroke="url(#gauge-g)" strokeWidth="18" strokeLinecap="round"
          pathLength="100" strokeDasharray={`${value} 200`} />
      </svg>
      <div className="gauge-label">{children}</div>
    </div>
  );
}
