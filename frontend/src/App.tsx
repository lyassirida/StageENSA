import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ThemeProvider } from './context/ThemeContext';
import { ToastProvider } from './components/ui/Toast';
import { Layout } from './components/Layout';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { AccountPage as ProfilPage } from './pages/AccountPage';
import { EtudiantDashboard } from './pages/etudiant/EtudiantDashboard';
import { OffresCatalogue } from './pages/etudiant/OffresCatalogue';
import { MesCandidatures } from './pages/etudiant/MesCandidatures';
import { MaConvention } from './pages/etudiant/MaConvention';
import { MonProfil } from './pages/etudiant/MonProfil';
import { EntrepriseDashboard } from './pages/entreprise/EntrepriseDashboard';
import { EntrepriseCandidatures } from './pages/entreprise/EntrepriseCandidatures';
import { EntrepriseConventions } from './pages/entreprise/EntrepriseConventions';
import { EnseignantDashboard } from './pages/enseignant/EnseignantDashboard';
import { CoordinateurDashboard } from './pages/coordinateur/CoordinateurDashboard';
import { CoordinateurGestion } from './pages/coordinateur/CoordinateurGestion';
import { CoordinateurSoutenances } from './pages/coordinateur/CoordinateurSoutenances';
import { CoordinateurAdmin } from './pages/coordinateur/CoordinateurAdmin';

const RoleGuard: React.FC<{ role?: string; children: React.ReactNode }> = ({ role, children }) => {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  if (role && user.role !== role) return <Navigate to="/login" replace />;
  return <>{children}</>;
};

const HomeRedirect: React.FC = () => {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  const map: Record<string, string> = {
    ETUDIANT: '/etudiant',
    ENTREPRISE: '/entreprise',
    ENSEIGNANT: '/enseignant',
    COORDINATEUR: '/coordinateur',
  };
  return <Navigate to={map[user.role] || '/login'} replace />;
};

export function App() {
  return (
    <ThemeProvider>
      <AuthProvider>
        <ToastProvider>
          <BrowserRouter>
            <Routes>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/register" element={<RegisterPage />} />
              <Route path="/" element={<HomeRedirect />} />

              <Route element={<RoleGuard><Layout /></RoleGuard>}>
                <Route path="/notifications" element={<NotificationsPage />} />

                <Route path="/etudiant" element={<RoleGuard role="ETUDIANT"><EtudiantDashboard /></RoleGuard>} />
                <Route path="/etudiant/offres" element={<RoleGuard role="ETUDIANT"><OffresCatalogue /></RoleGuard>} />
                <Route path="/etudiant/candidatures" element={<RoleGuard role="ETUDIANT"><MesCandidatures /></RoleGuard>} />
                <Route path="/etudiant/convention" element={<RoleGuard role="ETUDIANT"><MaConvention /></RoleGuard>} />
                <Route path="/etudiant/profil" element={<RoleGuard role="ETUDIANT"><MonProfil /></RoleGuard>} />

                <Route path="/entreprise" element={<RoleGuard role="ENTREPRISE"><EntrepriseDashboard /></RoleGuard>} />
                <Route path="/entreprise/candidatures" element={<RoleGuard role="ENTREPRISE"><EntrepriseCandidatures /></RoleGuard>} />
                <Route path="/entreprise/conventions" element={<RoleGuard role="ENTREPRISE"><EntrepriseConventions /></RoleGuard>} />
                <Route path="/entreprise/profil" element={<RoleGuard role="ENTREPRISE"><ProfilPage /></RoleGuard>} />

                <Route path="/enseignant" element={<RoleGuard role="ENSEIGNANT"><EnseignantDashboard /></RoleGuard>} />
                <Route path="/enseignant/profil" element={<RoleGuard role="ENSEIGNANT"><ProfilPage /></RoleGuard>} />

                <Route path="/coordinateur" element={<RoleGuard role="COORDINATEUR"><CoordinateurDashboard /></RoleGuard>} />
                <Route path="/coordinateur/gestion" element={<RoleGuard role="COORDINATEUR"><CoordinateurGestion /></RoleGuard>} />
                <Route path="/coordinateur/soutenances" element={<RoleGuard role="COORDINATEUR"><CoordinateurSoutenances /></RoleGuard>} />
                <Route path="/coordinateur/admin" element={<RoleGuard role="COORDINATEUR"><CoordinateurAdmin /></RoleGuard>} />
                <Route path="/coordinateur/profil" element={<RoleGuard role="COORDINATEUR"><ProfilPage /></RoleGuard>} />
              </Route>
            </Routes>
          </BrowserRouter>
        </ToastProvider>
      </AuthProvider>
    </ThemeProvider>
  );
}

export default App;
