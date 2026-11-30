import { Routes, Route, Navigate, useLocation, useParams } from 'react-router-dom';
import { useAuth } from './context/AuthContext';
import MainLayout from './layouts/MainLayout';
import AuthLayout from './layouts/AuthLayout';
import SplashPage from './pages/SplashPage';
import LoginPage from './pages/auth/LoginPage';
import OAuthCallbackPage from './pages/auth/OAuthCallbackPage';
import RegisterCandidatePage from './pages/auth/RegisterCandidatePage';
import RegisterRecruiterPage from './pages/auth/RegisterRecruiterPage';
import RegisterCompanyPage from './pages/auth/RegisterCompanyPage';
import ForgotPasswordPage from './pages/auth/ForgotPasswordPage';
import VerifyEmailPage from './pages/auth/VerifyEmailPage';
import ResetPasswordPage from './pages/auth/ResetPasswordPage';
import ChangePasswordPage from './pages/auth/ChangePasswordPage';
import RoleSelectionPage from './pages/auth/RoleSelectionPage';
import DashboardPage from './pages/DashboardPage';
import ProfilePage from './pages/profile/ProfilePage';
import PublicProfilePage from './pages/profile/PublicProfilePage';
import JobsPage from './pages/jobs/JobsPage';
import JobDetailPage from './pages/jobs/JobDetailPage';
import ApplicationsPage from './pages/applications/ApplicationsPage';
import NetworkPage from './pages/network/NetworkPage';
import MessagingPage from './pages/messaging/MessagingPage';
import NotificationsPage from './pages/notifications/NotificationsPage';
import SearchPage from './pages/search/SearchPage';
import CompanyPage from './pages/companies/CompanyPage';
import CompanyDashboardPage from './pages/companies/CompanyDashboardPage';
import RecruiterDashboardPage from './pages/recruiter/RecruiterDashboardPage';
import AdminDashboardPage from './pages/admin/AdminDashboardPage';
import SettingsPage from './pages/settings/SettingsPage';
import AIToolsPage from './pages/ai-tools/AIToolsPage';
import FeedPage from './pages/feed/feedpage';
import PostDetailPage from './pages/posts/PostDetailPage';
import InterviewPage from './pages/interview/interviewpage';
import LoadingScreen from './components/LoadingScreen';
import ErrorBoundary from './components/ErrorBoundary';

function CompanyDashboardRoute() {
  const { user } = useAuth();
  return user
    ? <MainLayout><CompanyDashboardPage /></MainLayout>
    : <Navigate to="/login" replace />;
}

function CompanyRoute() {
  return <CompanyPage />;
}

function ProtectedRoutes() {
  const { user } = useAuth();
  const location = useLocation();
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;

  return (
    <MainLayout>
      <Routes>
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/profile" element={<ProfilePage />} />
        <Route path="/jobs" element={<JobsPage />} />
        <Route path="/jobs/:id" element={<JobDetailPage />} />
        <Route path="/applications" element={<ApplicationsPage />} />
        <Route path="/network" element={<NetworkPage />} />
        <Route path="/messages" element={<MessagingPage />} />
        <Route path="/notifications" element={<NotificationsPage />} />
        <Route path="/search" element={<SearchPage />} />
        <Route path="/company/dashboard" element={<CompanyDashboardPage />} />
        <Route path="/recruiter/dashboard" element={<RecruiterDashboardPage />} />
        <Route path="/admin/dashboard" element={<AdminDashboardPage />} />
        <Route path="/settings" element={<SettingsPage />} />
        <Route path="/ai-tools" element={<AIToolsPage />} />
        <Route path="/feed" element={<FeedPage />} />
        <Route path="/posts/:id" element={<PostDetailPage />} />
        <Route path="/interviews" element={<InterviewPage />} />
        <Route path="*" element={<Navigate to="/dashboard" replace />} />
      </Routes>
    </MainLayout>
  );
}

export default function App() {
  const { loading } = useAuth();
  if (loading) return <LoadingScreen />;

  return (
    <ErrorBoundary>
      <Routes>
        <Route element={<AuthLayout />}>
          <Route path="/" element={<SplashPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/oauth2/callback" element={<OAuthCallbackPage />} />
          <Route path="/register/candidate" element={<RegisterCandidatePage />} />
          <Route path="/register/recruiter" element={<RegisterRecruiterPage />} />
          <Route path="/register/company" element={<RegisterCompanyPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/verify-email" element={<VerifyEmailPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/change-password" element={<ChangePasswordPage />} />
          <Route path="/role-selection" element={<RoleSelectionPage />} />
        </Route>
        <Route path="/public/profile/:slug" element={<PublicProfilePage />} />
        <Route path="/company/dashboard" element={<CompanyDashboardRoute />} />
        <Route path="/company/:id" element={<CompanyRoute />} />
        <Route path="/*" element={<ProtectedRoutes />} />
      </Routes>
    </ErrorBoundary>
  );
}
