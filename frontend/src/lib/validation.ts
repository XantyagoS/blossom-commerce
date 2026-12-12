import { parseAmountToMinor } from './format';

/**
 * Validación de formularios en el cliente. Replica las reglas del backend (anotaciones de los DTO),
 * para avisar antes de enviar; el backend sigue validando y sus 400 se muestran igual.
 */

/** Mensaje de error por campo; un campo sin clave es válido. */
export type FieldErrors<K extends string = string> = Partial<Record<K, string>>;

export const PASSWORD_MIN = 8;
export const PASSWORD_MAX = 72;
/** Igual que ProductRequest.MAX_PRICE del backend, en centavos. */
export const MAX_PRICE_MINOR = 1_000_000_000_000;

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function hasErrors(errors: FieldErrors): boolean {
  return Object.values(errors).some(Boolean);
}

function required(value: string, label: string): string | undefined {
  return value.trim() ? undefined : `${label} is required`;
}

function maxLength(value: string, max: number, label: string): string | undefined {
  return value.trim().length > max ? `${label} must be at most ${max} characters` : undefined;
}

export function validateEmail(value: string): string | undefined {
  return (
    required(value, 'Email') ??
    (EMAIL_PATTERN.test(value.trim()) ? undefined : 'Enter a valid email address, e.g. you@example.com') ??
    maxLength(value, 160, 'Email')
  );
}

export function validateLogin(values: { email: string; password: string }): FieldErrors<'email' | 'password'> {
  return {
    email: validateEmail(values.email),
    password: values.password ? undefined : 'Password is required',
  };
}

export function validateRegister(values: {
  name: string;
  email: string;
  password: string;
}): FieldErrors<'name' | 'email' | 'password'> {
  const { password } = values;
  let passwordError: string | undefined;
  if (!password) passwordError = 'Password is required';
  else if (password.length < PASSWORD_MIN) passwordError = `Password must be at least ${PASSWORD_MIN} characters`;
  else if (password.length > PASSWORD_MAX) passwordError = `Password must be at most ${PASSWORD_MAX} characters`;
  return {
    name: required(values.name, 'Name') ?? maxLength(values.name, 120, 'Name'),
    email: validateEmail(values.email),
    password: passwordError,
  };
}

export function validateCheckout(values: { shippingAddress: string }): FieldErrors<'shippingAddress'> {
  return {
    shippingAddress:
      required(values.shippingAddress, 'Shipping address') ??
      maxLength(values.shippingAddress, 300, 'Shipping address'),
  };
}

export interface ProductFormValues {
  name: string;
  description: string;
  price: string;
  stock: string;
  category: string;
  imageUrl: string;
}

export type ProductField = keyof ProductFormValues;

function isHttpUrl(value: string): boolean {
  try {
    const url = new URL(value);
    return url.protocol === 'http:' || url.protocol === 'https:';
  } catch {
    return false;
  }
}

export function validateProduct(values: ProductFormValues): FieldErrors<ProductField> {
  const errors: FieldErrors<ProductField> = {
    name: required(values.name, 'Name') ?? maxLength(values.name, 120, 'Name'),
    description: maxLength(values.description, 1000, 'Description'),
    category: maxLength(values.category, 60, 'Category'),
  };

  const price = parseAmountToMinor(values.price);
  if (!values.price.trim()) errors.price = 'Price is required';
  else if (price === null) errors.price = 'Enter a valid price with up to 2 decimals, e.g. 64.90';
  else if (price <= 0) errors.price = 'Price must be greater than 0';
  else if (price > MAX_PRICE_MINOR) errors.price = 'Price is too high';

  const stock = Number(values.stock);
  if (!values.stock.trim()) errors.stock = 'Stock is required';
  else if (!Number.isInteger(stock) || stock < 0) errors.stock = 'Stock must be a whole number, 0 or more';

  const imageUrl = values.imageUrl.trim();
  if (imageUrl && !isHttpUrl(imageUrl)) errors.imageUrl = 'Enter a full URL starting with http:// or https://';
  else errors.imageUrl = maxLength(imageUrl, 500, 'Image URL');

  return errors;
}

/** Filtro de precio del catálogo: importes opcionales en la moneda, mínimo ≤ máximo. */
export function validatePriceRange(values: { min: string; max: string }): FieldErrors<'min' | 'max'> {
  const errors: FieldErrors<'min' | 'max'> = {};
  const min = values.min.trim() ? parseAmountToMinor(values.min) : undefined;
  const max = values.max.trim() ? parseAmountToMinor(values.max) : undefined;
  if (min === null) errors.min = 'Enter a valid amount';
  if (max === null) errors.max = 'Enter a valid amount';
  if (typeof min === 'number' && typeof max === 'number' && min > max) {
    errors.max = 'Max must be greater than or equal to min';
  }
  return errors;
}
