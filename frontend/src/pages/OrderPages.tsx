import { useState, type FormEvent } from 'react';
import { Link, useLocation, useParams, useSearchParams } from 'react-router-dom';
import { ordersApi } from '../api/services';
import type { OrderResponse, OrderStatus, PaymentMethod } from '../api/types';
import { Page } from '../components/Layout';
import { Empty, ErrorMessage, Loading, Notice, Pagination } from '../components/Status';
import { formatDate, formatDateTime, formatMoney, ORDER_STATUS_LABEL, PAYMENT_METHOD_LABEL } from '../lib/format';
import { useAsync } from '../lib/useAsync';

function StatusPill({ status }: { status: OrderStatus }) {
  return <span className={status === 'PAID' ? 'pill pill-solid' : 'pill'}>{ORDER_STATUS_LABEL[status]}</span>;
}

function OrderLines({ order }: { order: OrderResponse }) {
  return (
    <div className="panel-body">
      {order.items.map((l, index) => (
        // productId es null si el producto se eliminó: la posición identifica la línea.
        <div key={index} className="line">
          <span>
            {l.quantity} × {l.productName}
          </span>
          <span>{formatMoney(l.lineTotal)}</span>
        </div>
      ))}
    </div>
  );
}

export function OrdersPage() {
  const [params, setParams] = useSearchParams();
  const page = Math.max(0, Number(params.get('page')) || 0);
  const { data, error, loading, reload } = useAsync((signal) => ordersApi.list({ page, size: 10 }, signal), [page]);

  return (
    <Page narrow>
      <h1>Order history</h1>
      {loading && !data && <Loading label="Loading orders…" />}
      <ErrorMessage error={error} onRetry={reload} />
      {data && data.content.length === 0 && (
        <Empty>
          <p>You haven't placed any orders yet.</p>
          <Link to="/" className="btn btn-primary">
            Browse products
          </Link>
        </Empty>
      )}
      {data && data.content.length > 0 && (
        <>
          <ul className="order-list">
            {data.content.map((o) => (
              <li key={o.id} className="panel">
                <div className="panel-head">
                  <Link to={`/orders/${o.id}`}>Order #{o.id}</Link>
                  <span className="muted">{formatDate(o.createdAt)}</span>
                  <StatusPill status={o.status} />
                  <span className="strong">{formatMoney(o.total)}</span>
                </div>
                <OrderLines order={o} />
              </li>
            ))}
          </ul>
          <Pagination
            page={data.page}
            totalPages={data.totalPages}
            onChange={(n) => setParams(n ? { page: String(n) } : {})}
          />
        </>
      )}
    </Page>
  );
}

const METHODS = Object.keys(PAYMENT_METHOD_LABEL) as PaymentMethod[];

function PaymentForm({ order, onPaid }: { order: OrderResponse; onPaid: (order: OrderResponse) => void }) {
  const [method, setMethod] = useState<PaymentMethod>('CREDIT_CARD');
  const [error, setError] = useState<unknown>(null);
  const [submitting, setSubmitting] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      // El pago simulado exige el importe exacto del pedido, en centavos.
      onPaid(await ordersApi.pay(order.id, { method, amount: order.total.amount }));
    } catch (err) {
      setError(err);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="panel" aria-labelledby="pay-title">
      <div className="panel-head">
        <h2 id="pay-title">Payment</h2>
        <span className="muted">Simulated · no card details needed</span>
      </div>
      <form className="form panel-body roomy" onSubmit={onSubmit}>
        <fieldset>
          <legend>Payment method</legend>
          {METHODS.map((m) => (
            <label key={m} className="radio">
              <input type="radio" name="method" value={m} checked={method === m} onChange={() => setMethod(m)} />
              {PAYMENT_METHOD_LABEL[m]}
            </label>
          ))}
        </fieldset>
        <ErrorMessage error={error} />
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Processing payment…' : `Pay ${formatMoney(order.total)}`}
        </button>
      </form>
    </section>
  );
}

export function OrderDetailPage() {
  const id = Number(useParams().id);
  const location = useLocation();
  const justCreated = Boolean((location.state as { justCreated?: boolean } | null)?.justCreated);
  const { data: order, error, loading, reload, setData } = useAsync((signal) => ordersApi.get(id, signal), [id]);
  const [paidNow, setPaidNow] = useState(false);

  return (
    <Page narrow>
      <Link to="/orders" className="back-link">
        ← Back to orders
      </Link>
      {loading && !order && <Loading label="Loading order…" />}
      <ErrorMessage error={error} onRetry={reload} />
      {order && (
        <>
          <h1>
            Order #{order.id} <StatusPill status={order.status} />
          </h1>
          {justCreated && order.status === 'CREATED' && !paidNow && (
            <Notice>Order #{order.id} placed successfully. Complete the payment below.</Notice>
          )}
          {paidNow && <Notice>Payment received. Thank you for your order!</Notice>}
          <div className={order.status === 'CREATED' ? 'two-col' : 'one-col'}>
            <section className="panel" aria-labelledby="items-title">
              <div className="panel-head">
                <h2 id="items-title">Items</h2>
                <span className="muted">{formatDate(order.createdAt)}</span>
              </div>
              <OrderLines order={order} />
              <div className="panel-foot">
                <span>Total</span>
                <span>{formatMoney(order.total)}</span>
              </div>
              <div className="panel-body roomy panel-section">
                <dl className="meta">
                  <dt>Ship to</dt>
                  <dd>{order.shippingAddress}</dd>
                  {order.payment && (
                    <>
                      <dt>Paid with</dt>
                      <dd>{PAYMENT_METHOD_LABEL[order.payment.method]}</dd>
                      <dt>Reference</dt>
                      <dd>
                        <code>{order.payment.reference}</code>
                      </dd>
                      <dt>Paid on</dt>
                      <dd>{formatDateTime(order.payment.paidAt)}</dd>
                    </>
                  )}
                </dl>
              </div>
            </section>
            {order.status === 'CREATED' && (
              <PaymentForm
                order={order}
                onPaid={(paid) => {
                  setData(paid);
                  setPaidNow(true);
                }}
              />
            )}
          </div>
        </>
      )}
    </Page>
  );
}
