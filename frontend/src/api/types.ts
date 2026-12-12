// Tipos derivados del documento OpenAPI del backend (GET /v3/api-docs).

export type Role = 'CUSTOMER' | 'ADMIN';
export type OrderStatus = 'CREATED' | 'PAID';
export type PaymentMethod = 'CREDIT_CARD' | 'DEBIT_CARD' | 'BANK_TRANSFER' | 'CASH_ON_DELIVERY';

/** Importe en unidades menores (centavos). Mostrar como amount / 10^decimals. */
export interface Money {
  amount: number;
  currency: string;
  decimals: number;
}

export interface FieldViolation {
  field: string;
  message: string;
}

/** Cuerpo uniforme de error del backend. */
export interface ApiError {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  errors?: FieldViolation[];
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface UserResponse {
  id: number;
  name: string;
  email: string;
  role: Role;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  user: UserResponse;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface ProductResponse {
  id: number;
  name: string;
  description: string | null;
  price: Money;
  stock: number;
  category: string | null;
  imageUrl: string | null;
  createdAt: string;
  updatedAt: string;
}

/** price en centavos (entero). */
export interface ProductRequest {
  name: string;
  description?: string;
  price: number;
  stock: number;
  category?: string;
  imageUrl?: string;
}

export interface ProductQuery {
  q?: string;
  category?: string;
  page?: number;
  size?: number;
  sort?: string;
}

export interface CartItemResponse {
  productId: number;
  productName: string;
  imageUrl: string | null;
  unitPrice: Money;
  quantity: number;
  lineTotal: Money;
  availableStock: number;
}

export interface CartResponse {
  id: string;
  items: CartItemResponse[];
  totalItems: number;
  subtotal: Money;
  createdAt: string;
  updatedAt: string;
}

export interface OrderItemResponse {
  productId: number;
  productName: string;
  unitPrice: Money;
  quantity: number;
  lineTotal: Money;
}

export interface PaymentResponse {
  method: PaymentMethod;
  reference: string;
  paidAt: string;
}

export interface OrderResponse {
  id: number;
  status: OrderStatus;
  customerId: number;
  customerName: string;
  customerEmail: string;
  shippingAddress: string;
  items: OrderItemResponse[];
  totalItems: number;
  total: Money;
  payment: PaymentResponse | null;
  createdAt: string;
}

export interface CheckoutRequest {
  shippingAddress: string;
}

/** amount en centavos; debe coincidir con el total del pedido. */
export interface PaymentRequest {
  method: PaymentMethod;
  amount: number;
}
