import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { Toaster } from 'react-hot-toast';
import { authoringRoutes } from './features/authoring/routes';
import { projectorRoutes } from './features/projector/routes';
import { member4Routes } from './features/member4Routes';

export function App() {
  return (
    <BrowserRouter>
      <Toaster position="top-right" />
      <Routes>
        {authoringRoutes}
        {projectorRoutes}
        {member4Routes}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}

export default App;
