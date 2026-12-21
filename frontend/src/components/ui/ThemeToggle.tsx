import React from 'react';
import { Moon, Sun } from 'lucide-react';
import { useTheme } from '../../context/ThemeContext';

export const ThemeToggle: React.FC = () => {
  const { theme, setTheme } = useTheme();

  return (
    <div className="ws-theme-switch" role="group" aria-label="Thème de l'interface">
      <button
        type="button"
        className={`ws-theme-option ${theme === 'light' ? 'active' : ''}`}
        onClick={() => setTheme('light')}
        title="Mode clair"
        aria-label="Activer le mode clair"
        aria-pressed={theme === 'light'}
      >
        <Sun size={13} />
      </button>
      <button
        type="button"
        className={`ws-theme-option ${theme === 'dark' ? 'active' : ''}`}
        onClick={() => setTheme('dark')}
        title="Mode sombre"
        aria-label="Activer le mode sombre"
        aria-pressed={theme === 'dark'}
      >
        <Moon size={13} />
      </button>
    </div>
  );
};
