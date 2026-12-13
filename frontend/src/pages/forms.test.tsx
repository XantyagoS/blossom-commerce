import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import { apiError, jsonResponse } from '../test/http';

const emptyPage = { content: [], page: 0, size: 12, totalElements: 0, totalPages: 0 };

function routeFetch(routes: Record<string, (url: URL) => Response>) {
  const fn = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(String(input), 'http://localhost');
    const handler = routes[`${init?.method ?? 'GET'} ${url.pathname}`];
    return handler ? handler(url) : jsonResponse(404, apiError(404, 'Sin mock'));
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

afterEach(() => localStorage.clear());

describe('validación en el cliente', () => {
  it('el login no llama al backend con un email inválido y marca el campo', async () => {
    const fetchMock = routeFetch({});
    renderApp('/login');

    await userEvent.type(screen.getByLabelText('Email'), 'ana@');
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));

    expect(await screen.findByText(/Enter a valid email address/)).toBeInTheDocument();
    expect(screen.getByText('Password is required')).toBeInTheDocument();
    expect(screen.getByLabelText(/^Email/)).toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByLabelText(/^Email/)).toHaveFocus();
    expect(fetchMock.mock.calls.some(([url]) => String(url).includes('/api/auth/login'))).toBe(false);
  });

  it('el registro exige una contraseña de al menos 8 caracteres y el error desaparece al corregirla', async () => {
    const fetchMock = routeFetch({});
    renderApp('/register');

    await userEvent.type(screen.getByLabelText('Full name'), 'Ana');
    await userEvent.type(screen.getByLabelText('Email'), 'ana@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'short');
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByText('Password must be at least 8 characters')).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => String(url).includes('/api/auth/register'))).toBe(false);

    await userEvent.type(screen.getByLabelText(/^Password/), '123');
    expect(screen.queryByText('Password must be at least 8 characters')).not.toBeInTheDocument();
  });
});

describe('filtros del catálogo', () => {
  it('carga las categorías del endpoint y filtra por rango de precio en centavos', async () => {
    const fetchMock = routeFetch({
      'GET /api/products': () => jsonResponse(200, emptyPage),
      'GET /api/products/categories': () => jsonResponse(200, ['bouquets', 'plants']),
    });
    renderApp('/');

    expect(await screen.findByRole('option', { name: 'plants' })).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText('Min price'), '20');
    await userEvent.type(screen.getByLabelText('Max price'), '64.90');

    await waitFor(() => {
      const listed = fetchMock.mock.calls.map(([url]) => new URL(String(url), 'http://localhost'));
      const products = listed.filter((u) => u.pathname === '/api/products');
      const last = products[products.length - 1];
      expect(last.searchParams.get('minPrice')).toBe('2000');
      expect(last.searchParams.get('maxPrice')).toBe('6490');
    });
  });

  it('combina búsqueda y precio aunque se escriban seguidos', async () => {
    const fetchMock = routeFetch({
      'GET /api/products': () => jsonResponse(200, emptyPage),
      'GET /api/products/categories': () => jsonResponse(200, []),
    });
    renderApp('/');

    await userEvent.type(screen.getByRole('searchbox'), 'bouquet');
    await userEvent.type(screen.getByLabelText('Max price'), '65');

    await waitFor(() => {
      const listed = fetchMock.mock.calls
        .map(([url]) => new URL(String(url), 'http://localhost'))
        .filter((u) => u.pathname === '/api/products');
      const last = listed[listed.length - 1];
      expect(last.searchParams.get('q')).toBe('bouquet');
      expect(last.searchParams.get('maxPrice')).toBe('6500');
    });
    expect(screen.getByRole('searchbox')).toHaveValue('bouquet');
  });

  it('no aplica un rango con mínimo mayor que máximo', async () => {
    const fetchMock = routeFetch({
      'GET /api/products': () => jsonResponse(200, emptyPage),
      'GET /api/products/categories': () => jsonResponse(200, []),
    });
    renderApp('/');

    await userEvent.type(screen.getByLabelText('Min price'), '50');
    await userEvent.type(screen.getByLabelText('Max price'), '10');

    expect(await screen.findByText('Max must be greater than or equal to min')).toBeInTheDocument();
    await new Promise((r) => setTimeout(r, 400));
    const withMax = fetchMock.mock.calls.filter(([url]) => String(url).includes('maxPrice='));
    expect(withMax).toHaveLength(0);
  });
});
