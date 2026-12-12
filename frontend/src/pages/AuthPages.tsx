import { useState, type FormEvent, type ReactNode } from 'react';
import { Link, Navigate, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import Logo from '../components/Logo';
import { FieldError, fieldProps, useFieldErrors } from '../components/FormField';
import { ErrorMessage, Notice } from '../components/Status';
import { validateLogin, validateRegister } from '../lib/validation';

function useRedirectTarget(): string {
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from;
  return isSafeRedirect(from) ? from : '/';
}

/** Solo rutas internas: rechaza URLs absolutas, "//host", barras invertidas y caracteres de control. */
export function isSafeRedirect(from: string | undefined): from is string {
  if (!from || !from.startsWith('/') || from.startsWith('//') || from.startsWith('/login')) return false;
  // eslint-disable-next-line no-control-regex
  return !/[\\\u0000-\u001f]/.test(from);
}

function AuthCard({ title, children }: { title: string; children: ReactNode }) {
  return (
    <main id="main" className="auth-page">
      <div className="auth-card">
        <Link to="/" aria-label="Blossom, go to products" className="logo-link">
          <Logo />
        </Link>
        <h1>{title}</h1>
        {children}
      </div>
    </main>
  );
}

export function LoginPage() {
  const { login, isAuthenticated, sessionExpired } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const location = useLocation();
  const target = useRedirectTarget();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<unknown>(null);
  const [submitting, setSubmitting] = useState(false);
  const { errors, check } = useFieldErrors(() => validateLogin({ email, password }));

  if (isAuthenticated && !submitting) return <Navigate to={target} replace />;

  async function onSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (!check(e.currentTarget)) return;
    setSubmitting(true);
    setError(null);
    try {
      await login({ email: email.trim(), password });
      navigate(target, { replace: true });
    } catch (err) {
      setError(err);
      setSubmitting(false);
    }
  }

  return (
    <AuthCard title="Log in">
      {(sessionExpired || params.get('expired')) && <Notice>Your session has expired. Please log in again.</Notice>}
      <form onSubmit={onSubmit} className="form" noValidate>
        <label className="field">
          Email
          <input
            type="email"
            autoComplete="email"
            required
            placeholder="you@example.com"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            {...fieldProps('email', errors.email)}
          />
          <FieldError name="email" error={errors.email} />
        </label>
        <label className="field">
          Password
          <input
            type="password"
            autoComplete="current-password"
            required
            placeholder="••••••••"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            {...fieldProps('password', errors.password)}
          />
          <FieldError name="password" error={errors.password} />
        </label>
        <ErrorMessage error={error} />
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Logging in…' : 'Log in'}
        </button>
      </form>
      <p className="alt">
        No account?{' '}
        <Link to="/register" state={location.state}>
          Create one
        </Link>
      </p>
    </AuthCard>
  );
}

export function RegisterPage() {
  const { register, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const target = useRedirectTarget();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<unknown>(null);
  const [submitting, setSubmitting] = useState(false);
  const { errors, check } = useFieldErrors(() => validateRegister({ name, email, password }));

  if (isAuthenticated && !submitting) return <Navigate to={target} replace />;

  async function onSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (!check(e.currentTarget)) return;
    setSubmitting(true);
    setError(null);
    try {
      await register({ name: name.trim(), email: email.trim(), password });
      navigate(target, { replace: true });
    } catch (err) {
      setError(err);
      setSubmitting(false);
    }
  }

  return (
    <AuthCard title="Create account">
      <form onSubmit={onSubmit} className="form" noValidate>
        <label className="field">
          Full name
          <input
            autoComplete="name"
            required
            maxLength={120}
            placeholder="Jane Doe"
            value={name}
            onChange={(e) => setName(e.target.value)}
            {...fieldProps('name', errors.name)}
          />
          <FieldError name="name" error={errors.name} />
        </label>
        <label className="field">
          Email
          <input
            type="email"
            autoComplete="email"
            required
            maxLength={160}
            placeholder="you@example.com"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            {...fieldProps('email', errors.email)}
          />
          <FieldError name="email" error={errors.email} />
        </label>
        <label className="field">
          Password
          <input
            type="password"
            autoComplete="new-password"
            required
            minLength={8}
            maxLength={72}
            placeholder="Min. 8 characters"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            {...fieldProps('password', errors.password)}
          />
          <FieldError name="password" error={errors.password} />
        </label>
        <ErrorMessage error={error} />
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Creating account…' : 'Create account'}
        </button>
      </form>
      <p className="alt">
        Already registered? <Link to="/login">Log in</Link>
      </p>
    </AuthCard>
  );
}
