import { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import type { ProductResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useCart } from '../cart/CartContext';
import { ErrorMessage, Stepper } from './Status';

export default function AddToCart({ product, withQuantity = false }: { product: ProductResponse; withQuantity?: boolean }) {
  const { isAuthenticated } = useAuth();
  const { addItem } = useCart();
  const location = useLocation();
  const [quantity, setQuantity] = useState(1);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [flash, setFlash] = useState('');

  if (product.stock <= 0) return <p className="sold-out">Out of stock</p>;

  if (!isAuthenticated) {
    return (
      <div className="add-to-cart">
        <Link to="/login" state={{ from: location.pathname + location.search }} className="btn btn-secondary btn-sm">
          Log in to buy
        </Link>
      </div>
    );
  }

  async function onAdd() {
    setBusy(true);
    setError(null);
    setFlash('');
    try {
      await addItem(product.id, quantity);
      setFlash(`${quantity} × ${product.name} added to cart.`);
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  }

  const button = (
    <button type="button" className="btn btn-primary" onClick={onAdd} disabled={busy}>
      {busy ? 'Adding…' : 'Add to cart'}
    </button>
  );

  return (
    <div className="add-to-cart">
      {withQuantity ? (
        <div className="buy-row">
          <Stepper value={quantity} max={product.stock} onChange={setQuantity} label="Quantity" />
          {button}
        </div>
      ) : (
        button
      )}
      <span role="status" className="flash">
        {flash && (
          <>
            {flash} <Link to="/cart">View cart</Link>
          </>
        )}
      </span>
      <ErrorMessage error={error} />
    </div>
  );
}
