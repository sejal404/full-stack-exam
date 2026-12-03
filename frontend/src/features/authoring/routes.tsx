import { Route } from 'react-router-dom';
import { ProtectedRoute } from '../../shared/components/ProtectedRoute';
import { LandingPage } from './LandingPage';
import { LoginPage } from './LoginPage';
import { RegisterPage } from './RegisterPage';
import { HostDashboardPage } from './HostDashboardPage';
import { QuizBuilderPage } from './QuizBuilderPage';

export const authoringRoutes = [
  <Route key="home" path="/" element={<LandingPage />} />,
  <Route key="login" path="/login" element={<LoginPage />} />,
  <Route key="register" path="/register" element={<RegisterPage />} />,
  <Route
    key="host-dashboard"
    path="/host/dashboard"
    element={
      <ProtectedRoute allowedRoles={['ROLE_HOST', 'ROLE_ADMIN']}>
        <HostDashboardPage />
      </ProtectedRoute>
    }
  />,
  <Route
    key="quiz-new"
    path="/host/quizzes/new"
    element={
      <ProtectedRoute allowedRoles={['ROLE_HOST', 'ROLE_ADMIN']}>
        <QuizBuilderPage />
      </ProtectedRoute>
    }
  />,
  <Route
    key="quiz-edit"
    path="/host/quizzes/:id/edit"
    element={
      <ProtectedRoute allowedRoles={['ROLE_HOST', 'ROLE_ADMIN']}>
        <QuizBuilderPage />
      </ProtectedRoute>
    }
  />,
];
