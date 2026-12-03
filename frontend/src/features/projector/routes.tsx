import { Route } from 'react-router-dom';
import { ProtectedRoute } from '../../shared/components/ProtectedRoute';
import { HostControlPage } from './HostControlPage';
import { ProjectorViewPage } from './ProjectorViewPage';

export const projectorRoutes = [
  <Route
    key="host-game-control"
    path="/host/games/:gameId"
    element={
      <ProtectedRoute allowedRoles={['ROLE_HOST', 'ROLE_ADMIN']}>
        <HostControlPage />
      </ProtectedRoute>
    }
  />,
  <Route key="projector-view" path="/projector/:pin" element={<ProjectorViewPage />} />,
];
