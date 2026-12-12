import type { Money, OrderStatus, PaymentMethod } from '../api/types';

/** Formatea un importe en unidades menores solo para mostrarlo ($64.90). */
export function formatMoney(money: Money, locale = 'en-US'): string {
  const value = money.amount / 10 ** money.decimals;
  return new Intl.NumberFormat(locale, {
    style: 'currency',
    currency: money.currency,
    minimumFractionDigits: money.decimals,
    maximumFractionDigits: money.decimals,
  }).format(value);
}

/** Convierte un texto como "64.90" a centavos (6490). Devuelve null si no es válido. */
export function parseAmountToMinor(input: string, decimals = 2): number | null {
  const normalized = input.trim().replace(',', '.');
  const pattern = new RegExp(`^\\d+(\\.\\d{1,${decimals}})?$`);
  if (!pattern.test(normalized)) return null;
  const [whole, fraction = ''] = normalized.split('.');
  return Number(whole) * 10 ** decimals + Number(fraction.padEnd(decimals, '0') || '0');
}

/** Inverso de parseAmountToMinor, para rellenar formularios. */
export function minorToInput(amount: number, decimals = 2): string {
  return (amount / 10 ** decimals).toFixed(decimals);
}

/** Fecha corta como en el diseño: "Nov 28, 2026". */
export function formatDate(iso: string): string {
  return new Intl.DateTimeFormat('en-US', { dateStyle: 'medium' }).format(new Date(iso));
}

export function formatDateTime(iso: string): string {
  return new Intl.DateTimeFormat('en-US', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(iso));
}

export const ORDER_STATUS_LABEL: Record<OrderStatus, string> = {
  CREATED: 'Awaiting payment',
  PAID: 'Paid',
};

export const PAYMENT_METHOD_LABEL: Record<PaymentMethod, string> = {
  CREDIT_CARD: 'Credit card',
  DEBIT_CARD: 'Debit card',
  BANK_TRANSFER: 'Bank transfer',
  CASH_ON_DELIVERY: 'Cash on delivery',
};
