import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ordersApi } from '../api/services';
import type { CartItemResponse } from '../api/types';
import { useCart } from '../cart/CartContext';
import { Page } from '../components/Layout';
import { FieldError, fieldProps, useFieldErrors } from '../components/FormField';
import { Empty, ErrorMessage, Loading, ProductImage, Stepper } from '../components/Status';
import { formatMoney } from '../lib/format';
import { validateCheckout } from '../lib/validation';

function CartRow({ item, onError }: { item: CartItemResponse; onError: (e: unknown) => void }) {
  const { updateItem, removeItem } = useCart();
  const [busy, setBusy] = useState(false);

  async function run(op: () => Promise<unknown>) {
    setBusy(true);
    onError(null);
    try {
      await op();
    } catch (e) {
      onError(e);
    } finally {
      setBusy(false);
    }
  }

  return (
    <li className="cart-row" aria-busy={busy}>
      <ProductImage src={item.imageUrl} alt="" className="thumb" />
      <div className="name">
        <Link to={`/products/${item.productId}`}>{item.productName}</Link>
        <span>{formatMoney(item.unitPrice)} each</span>
        {item.quantity > item.availableStock && (
          <span className="warning">Only {item.availableStock} left in stock.</span>
        )}
      </div>
      <Stepper
        size="sm"
        value={item.quantity}
        max={Math.max(item.availableStock, item.quantity)}
        disabled={busy}
        label={`Quantity of ${item.productName}`}
        onChange={(qty) => run(() => updateItem(item.productId, qty))}
      />
      <div className="line-total">{formatMoney(item.lineTotal)}</div>
      <button type="button" className="link-button" disabled={busy} onClick={() => run(() => removeItem(item.productId))}>
        Remove<span className="visually-hidden"> {item.productName}</span>
      </button>
    </li>
  );
}

export function CartPage() {
  const { cart, loading, error, refresh, clear } = useCart();
  const navigate = useNavigate();
  const [actionError, setActionError] = useState<unknown>(null);
  const [clearing, setClearing] = useState(false);

  async function onClear() {
    if (!window.confirm('Empty your cart?')) return;
    setClearing(true);
    setActionError(null);
    try {
      await clear();
    } catch (e) {
      setActionError(e);
    } finally {
      setClearing(false);
    }
  }

  return (
    <Page narrow>
      <h1>Shopping cart</h1>
      {loading && !cart && <Loading label="Loading cart…" />}
      <ErrorMessage error={error} onRetry={refresh} />
      {cart && cart.items.length === 0 && (
        <Empty>
          <p>Your cart is empty.</p>
          <Link to="/" className="btn btn-primary">
            Browse products
          </Link>
        </Empty>
      )}
      {cart && cart.items.length > 0 && (
        <>
          <ul className="cart-list">
            {cart.items.map((item) => (
              <CartRow key={item.productId} item={item} onError={setActionError} />
            ))}
          </ul>
          <ErrorMessage error={actionError} />
          <div className="summary">
            <div className="summary-line">
              <span>
                Subtotal ({cart.totalItems} {cart.totalItems === 1 ? 'item' : 'items'})
              </span>
              <span>{formatMoney(cart.subtotal)}</span>
            </div>
            <div className="summary-total">
              <span>Total</span>
              <span>{formatMoney(cart.subtotal)}</span>
            </div>
            <div className="summary-actions">
              <button type="button" className="btn btn-primary" onClick={() => navigate('/checkout')}>
                Place order
              </button>
              <button type="button" className="btn btn-secondary" onClick={onClear} disabled={clearing}>
                {clearing ? 'Emptying…' : 'Empty cart'}
              </button>
            </div>
          </div>
        </>
      )}
    </Page>
  );
}

export function CheckoutPage() {
  const { cart, loading, error: cartError, refresh, reset } = useCart();
  const navigate = useNavigate();
  const [address, setAddress] = useState('');
  const [error, setError] = useState<unknown>(null);
  const [submitting, setSubmitting] = useState(false);

  const { errors, check } = useFieldErrors(() => validateCheckout({ shippingAddress: address }));

  async function onSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (!check(e.currentTarget)) return;
    setSubmitting(true);
    setError(null);
    try {
      const order = await ordersApi.checkout({ shippingAddress: address.trim() });
      reset();
      navigate(`/orders/${order.id}`, { replace: true, state: { justCreated: true } });
    } catch (err) {
      setError(err);
      setSubmitting(false);
      void refresh();
    }
  }

  return (
    <Page narrow>
      <Link to="/cart" className="back-link">
        ← Back to cart
      </Link>
      <h1>Checkout</h1>
      {loading && !cart && <Loading label="Loading cart…" />}
      <ErrorMessage error={cartError} onRetry={refresh} />
      {cart && cart.items.length === 0 && !submitting && (
        <Empty>
          <p>Your cart is empty. Add something before placing an order.</p>
          <Link to="/" className="btn btn-primary">
            Browse products
          </Link>
        </Empty>
      )}
      {cart && cart.items.length > 0 && (
        <div className="two-col">
          <section className="panel" aria-labelledby="summary-title">
            <div className="panel-head">
              <h2 id="summary-title">Order summary</h2>
              <span>
                {cart.totalItems} {cart.totalItems === 1 ? 'item' : 'items'}
              </span>
            </div>
            <div className="panel-body">
              {cart.items.map((i) => (
                <div key={i.productId} className="line">
                  <span>
                    {i.quantity} × {i.productName}
                  </span>
                  <span>{formatMoney(i.lineTotal)}</span>
                </div>
              ))}
            </div>
            <div className="panel-foot">
              <span>Total</span>
              <span>{formatMoney(cart.subtotal)}</span>
            </div>
          </section>
          <form className="form" onSubmit={onSubmit} noValidate>
            <label className="field">
              Shipping address
              <textarea
                required
                maxLength={300}
                rows={4}
                value={address}
                onChange={(e) => setAddress(e.target.value)}
                autoComplete="street-address"
                placeholder="Street, number, city"
                {...fieldProps('shippingAddress', errors.shippingAddress)}
              />
              <FieldError name="shippingAddress" error={errors.shippingAddress} />
            </label>
            <ErrorMessage error={error} />
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Placing order…' : `Place order · ${formatMoney(cart.subtotal)}`}
            </button>
          </form>
        </div>
      )}
    </Page>
  );
}
