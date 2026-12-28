import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import dayjs from 'dayjs';
import 'dayjs/locale/fr';
import 'dayjs/locale/en';
import 'dayjs/locale/ar';
import { fr } from './locales/fr';
import { en } from './locales/en';
import { ar } from './locales/ar';

export type AppLang = 'fr' | 'en' | 'ar';
export const LANG_STORAGE_KEY = 'stage-ensa-lang';

export const LANGUAGES: { code: AppLang; short: string; label: string }[] = [
  { code: 'fr', short: 'FR', label: 'Français' },
  { code: 'en', short: 'EN', label: 'English' },
  { code: 'ar', short: 'AR', label: 'العربية' },
];

function getInitialLang(): AppLang {
  try {
    const saved = localStorage.getItem(LANG_STORAGE_KEY);
    if (saved === 'fr' || saved === 'en' || saved === 'ar') return saved;
  } catch {
    // ignore storage errors
  }
  return 'fr';
}

export function applyDocumentDirection(lang: string) {
  const normalized: AppLang = lang === 'en' || lang === 'ar' ? lang : 'fr';
  document.documentElement.lang = normalized;
  document.documentElement.dir = normalized === 'ar' ? 'rtl' : 'ltr';
  dayjs.locale(normalized);
}

const initialLang = getInitialLang();

i18n.use(initReactI18next).init({
  resources: {
    fr: { translation: fr },
    en: { translation: en },
    ar: { translation: ar },
  },
  lng: initialLang,
  fallbackLng: 'fr',
  interpolation: { escapeValue: false },
});

applyDocumentDirection(initialLang);

i18n.on('languageChanged', (lng) => {
  const normalized: AppLang = lng === 'en' || lng === 'ar' ? lng : 'fr';
  try {
    localStorage.setItem(LANG_STORAGE_KEY, normalized);
  } catch {
    // ignore storage errors
  }
  applyDocumentDirection(normalized);
});

export function setAppLanguage(lang: AppLang) {
  if (i18n.language !== lang) {
    i18n.changeLanguage(lang);
  }
}

export default i18n;
