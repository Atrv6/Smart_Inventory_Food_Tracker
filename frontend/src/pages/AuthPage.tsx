import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import { Logo } from '../components/Logo';
import { Button, Field, Input } from '../components/ui';
import { ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';

export function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const { login, register } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const isLogin = mode === 'login';

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setFieldErrors({});
    setBusy(true);
    try {
      if (isLogin) await login(email, password);
      else await register(name, email, password);
      const from = (location.state as { from?: string } | null)?.from;
      navigate(from ?? '/dashboard', { replace: true });
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        setFieldErrors(err.fieldErrors);
      } else setError('Something went wrong. Please try again.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      <div className="relative hidden overflow-hidden bg-gradient-to-br from-brand-700 via-brand-600 to-emerald-800 p-10 text-white lg:flex lg:flex-col">
        <Link to="/">
          <Logo light />
        </Link>
        <div className="my-auto max-w-md">
          <p className="text-3xl leading-snug font-semibold">Eat it before it expires.</p>
          <ul className="mt-6 space-y-3 text-emerald-50/90">
            <li>✓ Alerts before food goes off</li>
            <li>✓ Recipes built around what expires first</li>
            <li>✓ A shared pantry for the whole household</li>
          </ul>
        </div>
        <div className="pointer-events-none absolute -right-24 -bottom-24 text-[18rem] leading-none opacity-10 select-none">🥕</div>
      </div>

      <div className="flex items-center justify-center px-5 py-12">
        <div className="w-full max-w-sm">
          <Link to="/" className="mb-10 inline-block lg:hidden">
            <Logo />
          </Link>
          <h1 className="text-2xl font-semibold tracking-tight">{isLogin ? 'Welcome back' : 'Create your account'}</h1>
          <p className="mt-1 text-sm text-stone-500 dark:text-stone-400">
            {isLogin ? 'Sign in to your pantry.' : 'You get a personal household to start; invite others any time.'}
          </p>

          {error && (
            <div role="alert" className="mt-6 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2.5 text-sm text-rose-700 dark:border-rose-900/50 dark:bg-rose-950/40 dark:text-rose-300">
              {error}
            </div>
          )}

          <form onSubmit={submit} className="mt-6 space-y-4" noValidate>
            {!isLogin && (
              <Field label="Name" error={fieldErrors.name}>
                {(id) => <Input id={id} value={name} onChange={(e) => setName(e.target.value)} autoComplete="name" required maxLength={60} />}
              </Field>
            )}
            <Field label="Email" error={fieldErrors.email}>
              {(id) => (
                <Input id={id} type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" required placeholder="you@example.com" />
              )}
            </Field>
            <Field label="Password" error={fieldErrors.password} hint={isLogin ? undefined : 'At least 8 characters.'}>
              {(id) => (
                <Input
                  id={id}
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  autoComplete={isLogin ? 'current-password' : 'new-password'}
                  required
                  minLength={isLogin ? undefined : 8}
                />
              )}
            </Field>
            <Button type="submit" size="lg" className="w-full" loading={busy}>
              {isLogin ? 'Sign in' : 'Create account'}
            </Button>
          </form>

          <p className="mt-6 text-center text-sm text-stone-500 dark:text-stone-400">
            {isLogin ? "Don't have an account? " : 'Already have an account? '}
            <Link to={isLogin ? '/register' : '/login'} className="font-medium text-brand-700 hover:underline dark:text-brand-400">
              {isLogin ? 'Sign up' : 'Sign in'}
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
