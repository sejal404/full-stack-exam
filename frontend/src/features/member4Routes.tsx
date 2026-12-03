import { Route } from 'react-router-dom';
import { ProtectedRoute } from '../shared/components/ProtectedRoute';
import { PlayerJoinPage } from './player/PlayerJoinPage';
import { PlayerArenaPage } from './player/PlayerArenaPage';
import { AnalyticsReportPage, HostHistoryPage } from './report/AnalyticsReportPage';
import { AdminDashboardPage } from './admin/AdminDashboardPage';

export const member4Routes = [
  <Route key="join" path="/join" element={<PlayerJoinPage />} />,
  <Route key="join-pin" path="/join/:pin" element={<PlayerJoinPage />} />,
  <Route key="play-pin" path="/play/:pin" element={<PlayerArenaPage />} />,
  <Route
    key="host-history"
    path="/host/history"
    element={
      <ProtectedRoute allowedRoles={['ROLE_HOST', 'ROLE_ADMIN']}>
        <HostHistoryPage />
      </ProtectedRoute>
    }
  />,
  <Route
    key="host-report"
    path="/host/reports/:gameId"
    element={
      <ProtectedRoute allowedRoles={['ROLE_HOST', 'ROLE_ADMIN']}>
        <AnalyticsReportPage />
      </ProtectedRoute>
    }
  />,
  <Route
    key="admin-dashboard"
    path="/admin/dashboard"
    element={
      <ProtectedRoute allowedRoles={['ROLE_ADMIN']}>
        <AdminDashboardPage />
      </ProtectedRoute>
    }
  />,
];
