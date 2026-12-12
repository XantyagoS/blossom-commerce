import { describe, expect, it } from 'vitest';
import {
  hasErrors,
  validateCheckout,
  validateLogin,
  validatePriceRange,
  validateProduct,
  validateRegister,
} from './validation';

const validProduct = {
  name: 'Roses',
  description: '',
  price: '64.90',
  stock: '3',
  category: 'bouquets',
  imageUrl: '',
};

describe('validación de formularios', () => {
  it('login: email con formato válido y contraseña obligatoria', () => {
    expect(validateLogin({ email: '', password: '' })).toEqual({
      email: 'Email is required',
      password: 'Password is required',
    });
    expect(validateLogin({ email: 'ana@', password: 'x' }).email).toMatch(/valid email/);
    expect(hasErrors(validateLogin({ email: ' ana@example.com ', password: 'x' }))).toBe(false);
  });

  it('registro: nombre obligatorio y contraseña de 8 a 72 caracteres', () => {
    const errors = validateRegister({ name: '  ', email: 'ana@example.com', password: 'short' });
    expect(errors.name).toBe('Name is required');
    expect(errors.password).toBe('Password must be at least 8 characters');
    expect(validateRegister({ name: 'Ana', email: 'ana@example.com', password: 'x'.repeat(73) }).password).toBe(
      'Password must be at most 72 characters',
    );
    expect(hasErrors(validateRegister({ name: 'Ana', email: 'ana@example.com', password: 'secret123' }))).toBe(false);
  });

  it('checkout: dirección obligatoria de hasta 300 caracteres', () => {
    expect(validateCheckout({ shippingAddress: ' ' }).shippingAddress).toBe('Shipping address is required');
    expect(validateCheckout({ shippingAddress: 'x'.repeat(301) }).shippingAddress).toMatch(/at most 300/);
    expect(hasErrors(validateCheckout({ shippingAddress: '1 Main St' }))).toBe(false);
  });

  it('producto: precio positivo con hasta 2 decimales, stock entero y URL http(s)', () => {
    expect(hasErrors(validateProduct(validProduct))).toBe(false);
    expect(validateProduct({ ...validProduct, price: '' }).price).toBe('Price is required');
    expect(validateProduct({ ...validProduct, price: '1.999' }).price).toMatch(/valid price/);
    expect(validateProduct({ ...validProduct, price: '0' }).price).toBe('Price must be greater than 0');
    expect(validateProduct({ ...validProduct, stock: '-1' }).stock).toMatch(/whole number/);
    expect(validateProduct({ ...validProduct, stock: '1.5' }).stock).toMatch(/whole number/);
    expect(validateProduct({ ...validProduct, name: '' }).name).toBe('Name is required');
    expect(validateProduct({ ...validProduct, imageUrl: 'javascript:alert(1)' }).imageUrl).toMatch(/http/);
    expect(validateProduct({ ...validProduct, imageUrl: 'https://cdn.example.com/a.jpg' }).imageUrl).toBeUndefined();
  });

  it('rango de precio: importes opcionales y mínimo ≤ máximo', () => {
    expect(validatePriceRange({ min: '', max: '' })).toEqual({});
    expect(validatePriceRange({ min: 'abc', max: '' }).min).toBe('Enter a valid amount');
    expect(validatePriceRange({ min: '50', max: '20' }).max).toMatch(/greater than or equal/);
    expect(validatePriceRange({ min: '20', max: '20' })).toEqual({});
  });
});
