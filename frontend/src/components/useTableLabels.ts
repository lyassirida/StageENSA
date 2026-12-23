import { RefObject, useEffect } from 'react';

/**
 * Copies each column header onto its cells as `data-label`, so that tables can
 * be laid out as stacked cards on narrow screens (see components.css).
 */
export function useTableLabels(ref: RefObject<HTMLElement>) {
  useEffect(() => {
    const root = ref.current;
    if (!root) return;
    const apply = () => {
      root.querySelectorAll('table').forEach((table) => {
        const headers = Array.from(table.querySelectorAll('thead th'), (th) => th.textContent?.trim() ?? '');
        table.querySelectorAll<HTMLTableRowElement>('tbody tr').forEach((row) => {
          Array.from(row.cells).forEach((cell, i) => {
            if (cell.colSpan === 1 && headers[i]) cell.dataset.label = headers[i];
          });
        });
      });
    };
    apply();
    const observer = new MutationObserver(apply);
    observer.observe(root, { childList: true, subtree: true });
    return () => observer.disconnect();
  }, [ref]);
}
