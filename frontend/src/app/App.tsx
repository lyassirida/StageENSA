import Agenda from '../pages/agenda';
import { PdfViewer } from '../ui/pdf';
import { Center, Loader } from '@mantine/core';
import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth';
import { NotificationProvider } from './notifications';
import { MessageProvider } from './messages';
import Shell from './Shell';
import { Register } from '../pages/auth';
import { Login } from '../pages/login';
import { Account, Notifications } from '../pages/account';
import { Messages } from '../pages/messages';
import { Applications, Home, Internship, Offers } from '../pages/student';
import { CompanyApplications, CompanyConventions, CompanyOffers } from '../pages/company';
import { Juries, Supervision } from '../pages/teacher';
import { Admin, Overview, Defenses, Validations } from '../pages/coordinator';

const ROUTES = {
  ETUDIANT: { '/': Home, '/offres': Offers, '/candidatures': Applications, '/stage': Internship },
  ENTREPRISE: { '/': CompanyOffers, '/candidatures': CompanyApplications, '/conventions': CompanyConventions },
  ENSEIGNANT: { '/': Supervision, '/jurys': Juries },
  COORDINATEUR: { '/': Overview, '/validations': Validations, '/soutenances': Defenses, '/administration': Admin },
};

export default function App() {
  const { user, ready } = useAuth();
  if (!ready) return <Center h="100dvh"><Loader /></Center>;
  if (!user) return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route path="*" element={<Navigate to="/login" replace />} />
    </Routes>
  );
  return (
    <NotificationProvider>
      <MessageProvider>
        <Shell>
          <PdfViewer />
          <Routes>
            {Object.entries(ROUTES[user.role]).map(([path, Component]) => <Route key={path} path={path} element={<Component />} />)}
            <Route path="/messages" element={<Messages />} />
            <Route path="/notifications" element={<Notifications />} />
            <Route path="/compte" element={<Account />} />
            <Route path="/agenda" element={<Agenda />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </Shell>
      </MessageProvider>
    </NotificationProvider>
  );
}
