import { request } from './client';
import type {
  AuthResponse,
  CartResponse,
  CheckoutRequest,
  LoginRequest,
  OrderResponse,
  PageResponse,
  PaymentRequest,
  ProductQuery,
  ProductRequest,
  ProductResponse,
  RegisterRequest,
  UserResponse,
} from './types';

export const authApi = {
  register: (body: RegisterRequest) => request<AuthResponse>('/api/auth/register', { method: 'POST', body }),
  login: (body: LoginRequest) => request<AuthResponse>('/api/auth/login', { method: 'POST', body }),
  me: () => request<UserResponse>('/api/auth/me'),
};

export const productsApi = {
  list: (query: ProductQuery = {}, signal?: AbortSignal) =>
    request<PageResponse<ProductResponse>>('/api/products', { query: { ...query }, signal }),
  get: (id: number, signal?: AbortSignal) => request<ProductResponse>(`/api/products/${id}`, { signal }),
  categories: (signal?: AbortSignal) => request<string[]>('/api/products/categories', { signal }),
  create: (body: ProductRequest) => request<ProductResponse>('/api/products', { method: 'POST', body }),
  update: (id: number, body: ProductRequest) =>
    request<ProductResponse>(`/api/products/${id}`, { method: 'PUT', body }),
  remove: (id: number) => request<void>(`/api/products/${id}`, { method: 'DELETE' }),
};

export const cartApi = {
  get: () => request<CartResponse>('/api/cart'),
  addItem: (productId: number, quantity: number) =>
    request<CartResponse>('/api/cart/items', { method: 'POST', body: { productId, quantity } }),
  updateItem: (productId: number, quantity: number) =>
    request<CartResponse>(`/api/cart/items/${productId}`, { method: 'PUT', body: { quantity } }),
  removeItem: (productId: number) => request<CartResponse>(`/api/cart/items/${productId}`, { method: 'DELETE' }),
  clear: () => request<CartResponse>('/api/cart/items', { method: 'DELETE' }),
};

export const ordersApi = {
  list: (query: { page?: number; size?: number } = {}, signal?: AbortSignal) =>
    request<PageResponse<OrderResponse>>('/api/orders', { query, signal }),
  get: (id: number, signal?: AbortSignal) => request<OrderResponse>(`/api/orders/${id}`, { signal }),
  checkout: (body: CheckoutRequest) => request<OrderResponse>('/api/orders', { method: 'POST', body }),
  pay: (id: number, body: PaymentRequest) =>
    request<OrderResponse>(`/api/orders/${id}/payment`, { method: 'POST', body }),
};
