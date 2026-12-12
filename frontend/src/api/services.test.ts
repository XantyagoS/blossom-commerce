import { beforeEach, describe, expect, it, vi } from 'vitest';
import { apiError, jsonResponse, mockFetch, money } from '../test/http';
import { ApiRequestError, buildUrl, configureClient, request } from './client';
import { authApi, cartApi, ordersApi, productsApi } from './services';

describe('cliente HTTP', () => {
  const onUnauthorized = vi.fn();
  let token: string | null = null;

  beforeEach(() => {
    token = null;
    onUnauthorized.mockReset();
    configureClient({ getToken: () => token, onUnauthorized });
  });

  it('construye la query omitiendo valores vacíos', () => {
    expect(buildUrl('/api/products', { q: 'rosa', category: '', page: 0, size: undefined })).toBe(
      '/api/products?q=rosa&page=0',
    );
  });

  it('envía el token en Authorization y JSON en el cuerpo', async () => {
    token = 'abc';
    const fetchMock = mockFetch(jsonResponse(200, { ok: true }));
    await request('/api/cart/items', { method: 'POST', body: { productId: 1, quantity: 2 } });
    const [, init] = fetchMock.mock.calls[0];
    const headers = init?.headers as Record<string, string>;
    expect(headers.Authorization).toBe('Bearer abc');
    expect(headers['Content-Type']).toBe('application/json');
    expect(init?.body).toBe('{"productId":1,"quantity":2}');
  });

  it('no envía Authorization sin token', async () => {
    const fetchMock = mockFetch(jsonResponse(200, {}));
    await request('/api/products');
    expect((fetchMock.mock.calls[0][1]?.headers as Record<string, string>).Authorization).toBeUndefined();
  });

  it('convierte el cuerpo ApiError en ApiRequestError con errores por campo', async () => {
    mockFetch(
      jsonResponse(400, apiError(400, 'Validation failed', { errors: [{ field: 'name', message: 'must not be blank' }] })),
    );
    const error = (await request('/api/products').catch((e) => e)) as ApiRequestError;
    expect(error).toBeInstanceOf(ApiRequestError);
    expect(error.status).toBe(400);
    expect(error.message).toBe('Validation failed');
    expect(error.fieldErrors).toEqual([{ field: 'name', message: 'must not be blank' }]);
  });

  it('avisa de un 401 cuando había token (sesión caducada)', async () => {
    token = 'expired';
    mockFetch(jsonResponse(401, apiError(401, 'Invalid or expired token')));
    await expect(request('/api/cart')).rejects.toMatchObject({ status: 401 });
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
  });

  it('no trata como expiración un 401 sin token (credenciales incorrectas)', async () => {
    mockFetch(jsonResponse(401, apiError(401, 'Invalid email or password')));
    await expect(authApi.login({ email: 'a@b.c', password: 'x' })).rejects.toMatchObject({
      status: 401,
      message: 'Invalid email or password',
    });
    expect(onUnauthorized).not.toHaveBeenCalled();
  });

  it('sintetiza un error si el cuerpo no es ApiError', async () => {
    mockFetch(new Response('<html>', { status: 502, statusText: 'Bad Gateway' }));
    await expect(request('/api/products')).rejects.toMatchObject({ status: 502 });
  });

  it('informa de un error de red con status 0', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));
    await expect(request('/api/products')).rejects.toMatchObject({ status: 0 });
  });

  it('devuelve undefined en un 204', async () => {
    mockFetch(new Response(null, { status: 204 }));
    await expect(productsApi.remove(3)).resolves.toBeUndefined();
  });
});

describe('servicios', () => {
  beforeEach(() => configureClient({ getToken: () => 't', onUnauthorized: () => {} }));

  it('productsApi.list pasa búsqueda, filtros, orden y paginación', async () => {
    const fetchMock = mockFetch(jsonResponse(200, { content: [], page: 1, size: 8, totalElements: 0, totalPages: 0 }));
    await productsApi.list({ q: 'rose', category: 'bouquets', sort: 'price,DESC', page: 1, size: 8 });
    expect(fetchMock.mock.calls[0][0]).toBe('/api/products?q=rose&category=bouquets&sort=price%2CDESC&page=1&size=8');
  });

  it('productsApi.categories pide la lista de categorías', async () => {
    const fetchMock = mockFetch(jsonResponse(200, ['bouquets']));
    await expect(productsApi.categories()).resolves.toEqual(['bouquets']);
    expect(fetchMock.mock.calls[0][0]).toBe('/api/products/categories');
  });

  it('productsApi.update hace PUT con el precio en centavos', async () => {
    const fetchMock = mockFetch(jsonResponse(200, { id: 5 }));
    await productsApi.update(5, { name: 'Tulips', price: 2990, stock: 4 });
    expect(fetchMock.mock.calls[0][0]).toBe('/api/products/5');
    expect(fetchMock.mock.calls[0][1]?.method).toBe('PUT');
    expect(JSON.parse(fetchMock.mock.calls[0][1]?.body as string)).toEqual({ name: 'Tulips', price: 2990, stock: 4 });
  });

  it('cartApi usa las rutas del carrito', async () => {
    const cart = { id: 'c', items: [], totalItems: 0, subtotal: money(0), createdAt: '', updatedAt: '' };
    const fetchMock = mockFetch(jsonResponse(200, cart), jsonResponse(200, cart), jsonResponse(200, cart), jsonResponse(200, cart));
    await cartApi.addItem(7, 2);
    await cartApi.updateItem(7, 3);
    await cartApi.removeItem(7);
    await cartApi.clear();
    expect(fetchMock.mock.calls.map(([url, init]) => `${init?.method} ${url}`)).toEqual([
      'POST /api/cart/items',
      'PUT /api/cart/items/7',
      'DELETE /api/cart/items/7',
      'DELETE /api/cart/items',
    ]);
    expect(JSON.parse(fetchMock.mock.calls[1][1]?.body as string)).toEqual({ quantity: 3 });
  });

  it('ordersApi.checkout y pay envían los cuerpos del contrato', async () => {
    const fetchMock = mockFetch(jsonResponse(201, { id: 9 }), jsonResponse(200, { id: 9, status: 'PAID' }));
    await ordersApi.checkout({ shippingAddress: 'Calle 1' });
    await ordersApi.pay(9, { method: 'CREDIT_CARD', amount: 6490 });
    expect(fetchMock.mock.calls[0][0]).toBe('/api/orders');
    expect(fetchMock.mock.calls[1][0]).toBe('/api/orders/9/payment');
    expect(JSON.parse(fetchMock.mock.calls[1][1]?.body as string)).toEqual({ method: 'CREDIT_CARD', amount: 6490 });
  });

  it('propaga el 422 de un pago con importe incorrecto', async () => {
    mockFetch(jsonResponse(422, apiError(422, 'Payment amount does not match the order total')));
    await expect(ordersApi.pay(9, { method: 'CREDIT_CARD', amount: 1 })).rejects.toMatchObject({ status: 422 });
  });
});
