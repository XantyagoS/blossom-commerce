import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import App from '../App';
import { apiError, jsonResponse, money } from '../test/http';
import { loadSession, SESSION_KEY } from './AuthContext';

const customer = { id: 1, name: 'Ana', email: 'ana@example.com', role: 'CUSTOMER', createdAt: '2026-01-01T00:00:00Z' };
const admin = { ...customer, id: 2, name: 'Root', role: 'ADMIN' };
const future = () => new Date(Date.now() + 3600_000).toISOString();
const emptyCart = { id: 'c1', items: [], totalItems: 0, subtotal: money(0), createdAt: '', updatedAt: '' };
const emptyPage = { content: [], page: 0, size: 8, totalElements: 0, totalPages: 0 };

/** fetch simulado que responde según método y ruta. */
function routeFetch(routes: Record<string, (init?: RequestInit) => Response>) {
  const fn = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(String(input), 'http://localhost');
    const key = `${init?.method ?? 'GET'} ${url.pathname}`;
    const handler = routes[key];
    if (!handler) return jsonResponse(404, apiError(404, `Sin mock para ${key}`));
    return handler(init);
  });
  vi.stubGlobal('fetch', fn);
  return fn;
}

function renderApp(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]} future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <App />
    </MemoryRouter>,
  );
}

function storeSession(user = customer, expiresAt = future(), accessToken = 'tok') {
  localStorage.setItem(SESSION_KEY, JSON.stringify({ accessToken, expiresAt, user }));
}

describe('flujo de autenticación', () => {
  it('inicia sesión, guarda el token y vuelve a la página protegida', async () => {
    const fetchMock = routeFetch({
      'POST /api/auth/login': () =>
        jsonResponse(200, { accessToken: 'jwt-1', tokenType: 'Bearer', expiresAt: future(), user: customer }),
      'GET /api/cart': () => jsonResponse(200, emptyCart),
      'GET /api/orders': () => jsonResponse(200, emptyPage),
    });
    renderApp('/orders');

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText('Email'), 'ana@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'secret123');
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));

    expect(await screen.findByRole('heading', { name: 'Order history' })).toBeInTheDocument();
    expect(screen.getByText('ana@example.com')).toBeInTheDocument();
    expect(loadSession()?.accessToken).toBe('jwt-1');

    const ordersCall = fetchMock.mock.calls.find(([url]) => String(url).startsWith('/api/orders'));
    expect((ordersCall?.[1]?.headers as Record<string, string>).Authorization).toBe('Bearer jwt-1');
  });

  it('muestra el ApiError del backend si las credenciales son incorrectas', async () => {
    routeFetch({
      'POST /api/auth/login': () => jsonResponse(401, apiError(401, 'Invalid email or password')),
    });
    renderApp('/login');
    await userEvent.type(screen.getByLabelText('Email'), 'ana@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'wrong');
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password');
    expect(loadSession()).toBeNull();
  });

  it('registra un cliente y muestra los errores de validación por campo', async () => {
    let calls = 0;
    routeFetch({
      'POST /api/auth/register': () =>
        ++calls === 1
          ? jsonResponse(409, apiError(409, 'Email already registered'))
          : jsonResponse(201, { accessToken: 'jwt-2', tokenType: 'Bearer', expiresAt: future(), user: customer }),
      'GET /api/products': () => jsonResponse(200, emptyPage),
      'GET /api/cart': () => jsonResponse(200, emptyCart),
    });
    renderApp('/register');
    await userEvent.type(screen.getByLabelText('Full name'), 'Ana');
    await userEvent.type(screen.getByLabelText('Email'), 'ana@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'secret123');
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Email already registered');

    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));
    expect(await screen.findByRole('heading', { name: 'Products' })).toBeInTheDocument();
    expect(loadSession()?.accessToken).toBe('jwt-2');
  });

  it('cierra sesión y oculta la navegación privada', async () => {
    storeSession();
    routeFetch({
      'GET /api/products': () => jsonResponse(200, emptyPage),
      'GET /api/cart': () => jsonResponse(200, emptyCart),
    });
    renderApp('/');
    expect(await screen.findByRole('link', { name: 'Orders' })).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Log out' }));
    expect(screen.queryByRole('link', { name: 'Orders' })).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Log in' })).toBeInTheDocument();
    expect(localStorage.getItem(SESSION_KEY)).toBeNull();
  });

  it('al cerrar sesión desde una página protegida vuelve al catálogo, no al login', async () => {
    storeSession();
    routeFetch({
      'GET /api/products': () => jsonResponse(200, emptyPage),
      'GET /api/cart': () => jsonResponse(200, emptyCart),
      'GET /api/orders': () => jsonResponse(200, emptyPage),
    });
    renderApp('/orders');
    expect(await screen.findByRole('heading', { name: 'Order history' })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Log out' }));
    expect(await screen.findByRole('heading', { name: 'Products' })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Log in' })).not.toBeInTheDocument();
  });

  it('redirige al login cuando el backend responde 401 (token caducado)', async () => {
    storeSession();
    routeFetch({
      'GET /api/cart': () => jsonResponse(401, apiError(401, 'Jwt expired')),
      'GET /api/orders': () => jsonResponse(401, apiError(401, 'Jwt expired')),
    });
    renderApp('/orders');

    expect(await screen.findByText(/Your session has expired/)).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument();
    expect(localStorage.getItem(SESSION_KEY)).toBeNull();
  });

  it('descarta al cargar una sesión ya expirada', () => {
    storeSession(customer, new Date(Date.now() - 1000).toISOString());
    expect(loadSession()).toBeNull();
    expect(localStorage.getItem(SESSION_KEY)).toBeNull();
  });

  it('expira la sesión al llegar expiresAt sin peticiones', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      storeSession(customer, new Date(Date.now() + 5000).toISOString());
      routeFetch({
        'GET /api/products': () => jsonResponse(200, emptyPage),
        'GET /api/cart': () => jsonResponse(200, emptyCart),
      });
      renderApp('/');
      expect(await screen.findByRole('button', { name: 'Log out' })).toBeInTheDocument();
      await act(async () => {
        vi.advanceTimersByTime(6000);
      });
      await waitFor(() => expect(screen.getByText(/Your session has expired/)).toBeInTheDocument());
    } finally {
      vi.useRealTimers();
    }
  });
});

describe('rutas por rol', () => {
  it('un cliente no puede entrar en la administración', async () => {
    storeSession(customer);
    routeFetch({ 'GET /api/cart': () => jsonResponse(200, emptyCart) });
    renderApp('/admin/products');
    expect(await screen.findByText('This section is for administrators only.')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Admin' })).not.toBeInTheDocument();
  });

  it('un admin ve la administración en la navegación', async () => {
    storeSession(admin);
    routeFetch({
      'GET /api/cart': () => jsonResponse(200, emptyCart),
      'GET /api/products': () =>
        jsonResponse(200, {
          ...emptyPage,
          content: [{ id: 1, name: 'Red Rose Bouquet', price: money(6490), stock: 3, category: 'bouquets', imageUrl: null }],
          totalElements: 1,
          totalPages: 1,
        }),
    });
    renderApp('/admin/products');
    expect(await screen.findByRole('heading', { name: 'Manage products' })).toBeInTheDocument();
    expect(await screen.findByRole('link', { name: 'Red Rose Bouquet' })).toBeInTheDocument();
    expect(screen.getByText('$64.90')).toBeInTheDocument();
  });
});

describe('isSafeRedirect', () => {
  it('acepta rutas internas y rechaza redirecciones a otros orígenes', async () => {
    const { isSafeRedirect } = await import('../pages/AuthPages');
    expect(isSafeRedirect('/orders/3?x=1')).toBe(true);
    for (const bad of [undefined, '', 'https://evil.com', '//evil.com', '/\\evil.com', '/\tevil', '/login']) {
      expect(isSafeRedirect(bad)).toBe(false);
    }
  });
});
