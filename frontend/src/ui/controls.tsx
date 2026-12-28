import { useComputedColorScheme, useMantineColorScheme } from '@mantine/core';
import { useTranslation } from 'react-i18next';
import { IconMoon, IconSun } from './icons';
import { LANGUAGES, setAppLanguage, type AppLang } from '../i18n';

interface ControlsProps {
  /** Use 'login' variant for the cover page top bar classes, 'app' for internal pages. */
  variant?: 'app' | 'login';
}

/** Unified, balanced Language (FR / EN / AR) + Theme (Light / Dark) pill controls. */
export function AppearanceControls({ variant = 'app' }: ControlsProps) {
  const { i18n, t } = useTranslation();
  const { setColorScheme } = useMantineColorScheme();
  const theme = useComputedColorScheme('dark', { getInitialValueInEffect: false });
  const currentLang: AppLang = i18n.language === 'en' || i18n.language === 'ar' ? i18n.language : 'fr';

  const wrapCls = variant === 'login' ? 'ol-appearance-group' : 'appearance-group';
  const segCls = variant === 'login' ? 'ol-ws-theme-switch' : 'seg-pill';
  const optCls = variant === 'login' ? 'ol-ws-theme-option' : 'seg-opt';
  const activeCls = variant === 'login' ? 'ol-active' : 'active';

  return (
    <div className={wrapCls}>
      <div className={segCls} role="group" aria-label={t('lang.label')}>
        {LANGUAGES.map(({ code, short, label }) => (
          <button
            key={code}
            type="button"
            title={label}
            aria-label={label}
            aria-pressed={currentLang === code}
            className={`${optCls} lang-opt ${currentLang === code ? activeCls : ''}`}
            onClick={() => setAppLanguage(code)}
          >
            {short}
          </button>
        ))}
      </div>
      <div className={segCls} role="group" aria-label={t('theme.group')}>
        {([
          ['light', t('theme.light'), IconSun],
          ['dark', t('theme.dark'), IconMoon],
        ] as const).map(([value, label, Icon]) => (
          <button
            key={value}
            type="button"
            title={label}
            aria-label={label}
            aria-pressed={theme === value}
            className={`${optCls} ${theme === value ? activeCls : ''}`}
            onClick={() => setColorScheme(value)}
          >
            <Icon size={variant === 'login' ? 14 : 15} />
          </button>
        ))}
      </div>
    </div>
  );
}
