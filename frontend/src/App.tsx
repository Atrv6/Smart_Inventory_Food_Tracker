import { lazy, Suspense, type ReactNode } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router';
import { AppShell } from './components/AppShell';
import { Spinner } from './components/ui';
import { useAuth } from './lib/auth';
import { AuthPage } from './pages/AuthPage';
import { LandingPage } from './pages/LandingPage';

// Feature pages are code-split so the landing/login pages stay light.
const DashboardPage = lazy(() => import('./pages/DashboardPage'));
const PantryPage = lazy(() => import('./pages/PantryPage'));
const ShoppingPage = lazy(() => import('./pages/ShoppingPage'));
const RecipesPage = lazy(() => import('./pages/RecipesPage'));
const NutritionPage = lazy(() => import('./pages/NutritionPage'));
const WastePage = lazy(() => import('./pages/WastePage'));
const HouseholdPage = lazy(() => import('./pages/HouseholdPage'));
const SettingsPage = lazy(() => import('./pages/SettingsPage'));

function FullPageSpinner() {
  return (
    <div className="grid min-h-[60vh] place-items-center">
      <Spinner className="h-7 w-7" />
    </div>
  );
}

function RequireAuth({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <FullPageSpinner />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  return children;
}

function PublicOnly({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <FullPageSpinner />;
  // after signing in, return to the page that sent the user to /login (if any)
  const from = (location.state as { from?: string } | null)?.from;
  return user ? <Navigate to={from?.startsWith('/') ? from : '/dashboard'} replace /> : children;
}

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<PublicOnly><LandingPage /></PublicOnly>} />
      <Route path="/login" element={<PublicOnly><AuthPage mode="login" /></PublicOnly>} />
      <Route path="/register" element={<PublicOnly><AuthPage mode="register" /></PublicOnly>} />
      <Route
        element={
          <RequireAuth>
            <AppShell />
          </RequireAuth>
        }
      >
        {(
          [
            ['/dashboard', DashboardPage],
            ['/pantry', PantryPage],
            ['/shopping', ShoppingPage],
            ['/recipes', RecipesPage],
            ['/nutrition', NutritionPage],
            ['/waste', WastePage],
            ['/household', HouseholdPage],
            ['/settings', SettingsPage],
          ] as const
        ).map(([path, Page]) => (
          <Route
            key={path}
            path={path}
            element={
              <Suspense fallback={<FullPageSpinner />}>
                <Page />
              </Suspense>
            }
          />
        ))}
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
