import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { localStorageColorSchemeManager, MantineProvider } from '@mantine/core';
import { ModalsProvider } from '@mantine/modals';
import { Notifications } from '@mantine/notifications';
import { DatesProvider } from '@mantine/dates';
import { useTranslation } from 'react-i18next';
import '@fontsource-variable/geist';
import '@fontsource-variable/manrope';
import '@fontsource-variable/fraunces';
import '@mantine/core/styles.css';
import '@mantine/dates/styles.css';
import '@mantine/notifications/styles.css';
import './i18n';
import './styles.css';
import { theme } from './theme';
import { AuthProvider } from './app/auth';
import App from './app/App';

const colorSchemeManager = localStorageColorSchemeManager({ key: 'stage-ensa-color-scheme' });

function LocalizedProviders() {
  const { i18n, t } = useTranslation();
  const locale = i18n.language === 'en' || i18n.language === 'ar' ? i18n.language : 'fr';
  return (
    <DatesProvider settings={{ locale }}>
      <ModalsProvider labels={{ confirm: t('common.confirm'), cancel: t('common.cancel') }}>
        <Notifications position={locale === 'ar' ? 'top-left' : 'top-right'} />
        <BrowserRouter>
          <AuthProvider>
            <App />
          </AuthProvider>
        </BrowserRouter>
      </ModalsProvider>
    </DatesProvider>
  );
}

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <MantineProvider theme={theme} defaultColorScheme="dark" colorSchemeManager={colorSchemeManager}>
      <LocalizedProviders />
    </MantineProvider>
  </React.StrictMode>,
);
