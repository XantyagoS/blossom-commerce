import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { Page } from '../components/Layout';
import { useAuth } from './AuthContext';

/** Exige sesión iniciada; si no, envía al login y vuelve después. */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { isAuthenticated } = useAuth();
  const location = useLocation();
  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  return <>{children}</>;
}

/** Exige rol ADMIN. El backend también lo valida (403). */
export function RequireAdmin({ children }: { children: ReactNode }) {
  const { isAuthenticated, isAdmin } = useAuth();
  const location = useLocation();
  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  if (!isAdmin) {
    return (
      <Page>
        <h1>Restricted area</h1>
        <div className="notice notice-error" role="alert">
          <p>This section is for administrators only.</p>
        </div>
      </Page>
    );
  }
  return <>{children}</>;
}
