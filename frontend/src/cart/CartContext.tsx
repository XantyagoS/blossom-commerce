import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { cartApi } from '../api/services';
import type { CartResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';

interface CartContextValue {
  cart: CartResponse | null;
  loading: boolean;
  error: unknown;
  refresh: () => Promise<void>;
  addItem: (productId: number, quantity: number) => Promise<CartResponse>;
  updateItem: (productId: number, quantity: number) => Promise<CartResponse>;
  removeItem: (productId: number) => Promise<CartResponse>;
  clear: () => Promise<CartResponse>;
  /** Tras el checkout el backend vacía el carrito; esto lo refleja sin otra petición. */
  reset: () => void;
}

const CartContext = createContext<CartContextValue | null>(null);

export function CartProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const userId = user?.id ?? null;
  const [cart, setCart] = useState<CartResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setCart(await cartApi.get());
    } catch (e) {
      setError(e);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    setCart(null);
    if (userId !== null) void refresh();
  }, [userId, refresh]);

  const apply = useCallback(async (op: Promise<CartResponse>) => {
    const next = await op;
    setCart(next);
    return next;
  }, []);

  const value = useMemo<CartContextValue>(
    () => ({
      cart,
      loading,
      error,
      refresh,
      addItem: (id, qty) => apply(cartApi.addItem(id, qty)),
      updateItem: (id, qty) => apply(cartApi.updateItem(id, qty)),
      removeItem: (id) => apply(cartApi.removeItem(id)),
      clear: () => apply(cartApi.clear()),
      reset: () => setCart((c) => (c ? { ...c, items: [], totalItems: 0, subtotal: { ...c.subtotal, amount: 0 } } : c)),
    }),
    [cart, loading, error, refresh, apply],
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart(): CartContextValue {
  const ctx = useContext(CartContext);
  if (!ctx) throw new Error('useCart debe usarse dentro de CartProvider');
  return ctx;
}
