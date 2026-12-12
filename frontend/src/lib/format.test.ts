import { describe, expect, it } from 'vitest';
import { formatMoney, minorToInput, parseAmountToMinor } from './format';

describe('formatMoney', () => {
  it('muestra centavos como importe en USD', () => {
    expect(formatMoney({ amount: 6490, currency: 'USD', decimals: 2 }, 'en-US')).toBe('$64.90');
    expect(formatMoney({ amount: 5, currency: 'USD', decimals: 2 }, 'en-US')).toBe('$0.05');
    expect(formatMoney({ amount: 123456789, currency: 'USD', decimals: 2 }, 'en-US')).toBe('$1,234,567.89');
  });
});

describe('parseAmountToMinor', () => {
  it('convierte texto a centavos sin errores de coma flotante', () => {
    expect(parseAmountToMinor('64.90')).toBe(6490);
    expect(parseAmountToMinor('0.29')).toBe(29);
    expect(parseAmountToMinor('19,9')).toBe(1990);
    expect(parseAmountToMinor('12')).toBe(1200);
  });

  it('rechaza valores no válidos', () => {
    expect(parseAmountToMinor('')).toBeNull();
    expect(parseAmountToMinor('-1')).toBeNull();
    expect(parseAmountToMinor('1.234')).toBeNull();
    expect(parseAmountToMinor('abc')).toBeNull();
  });

  it('minorToInput es el inverso', () => {
    expect(minorToInput(6490)).toBe('64.90');
  });
});
