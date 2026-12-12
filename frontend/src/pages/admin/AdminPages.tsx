import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { ApiRequestError } from '../../api/client';
import { productsApi } from '../../api/services';
import type { ProductRequest, ProductResponse } from '../../api/types';
import { Page } from '../../components/Layout';
import { Empty, ErrorMessage, Loading, Pagination } from '../../components/Status';
import { formatMoney, minorToInput, parseAmountToMinor } from '../../lib/format';
import { useAsync } from '../../lib/useAsync';

export function AdminProductsPage() {
  const [params, setParams] = useSearchParams();
  const page = Math.max(0, Number(params.get('page')) || 0);
  const { data, error, loading, reload } = useAsync(
    (signal) => productsApi.list({ page, size: 20, sort: 'id,ASC' }, signal),
    [page],
  );
  const [deleteError, setDeleteError] = useState<unknown>(null);
  const [deleting, setDeleting] = useState<number | null>(null);

  async function onDelete(product: ProductResponse) {
    if (!window.confirm(`Delete "${product.name}"? This cannot be undone.`)) return;
    setDeleting(product.id);
    setDeleteError(null);
    try {
      await productsApi.remove(product.id);
      reload();
    } catch (e) {
      setDeleteError(e);
    } finally {
      setDeleting(null);
    }
  }

  return (
    <Page>
      <div className="page-header">
        <h1>Manage products</h1>
        <Link to="/admin/products/new" className="btn btn-primary">
          New product
        </Link>
      </div>
      {loading && !data && <Loading label="Loading products…" />}
      <ErrorMessage error={error} onRetry={reload} />
      <ErrorMessage error={deleteError} />
      {data && data.content.length === 0 && (
        <Empty>
          <p>There are no products yet. Create the first one.</p>
        </Empty>
      )}
      {data && data.content.length > 0 && (
        <>
          <div className="table-wrap">
            <table className="table">
              <caption className="visually-hidden">Products</caption>
              <thead>
                <tr>
                  <th scope="col">ID</th>
                  <th scope="col">Name</th>
                  <th scope="col">Category</th>
                  <th scope="col" className="num">
                    Price
                  </th>
                  <th scope="col" className="num">
                    Stock
                  </th>
                  <th scope="col">
                    <span className="visually-hidden">Actions</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((p) => (
                  <tr key={p.id}>
                    <td>{p.id}</td>
                    <td>
                      <Link to={`/products/${p.id}`}>{p.name}</Link>
                    </td>
                    <td>{p.category ?? '—'}</td>
                    <td className="num">{formatMoney(p.price)}</td>
                    <td className="num">{p.stock}</td>
                    <td>
                      <div className="actions">
                        <Link to={`/admin/products/${p.id}/edit`}>
                          Edit<span className="visually-hidden"> {p.name}</span>
                        </Link>
                        <button
                          type="button"
                          className="link-button"
                          disabled={deleting === p.id}
                          onClick={() => onDelete(p)}
                        >
                          {deleting === p.id ? 'Deleting…' : 'Delete'}
                          <span className="visually-hidden"> {p.name}</span>
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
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

interface FormState {
  name: string;
  description: string;
  price: string;
  stock: string;
  category: string;
  imageUrl: string;
}

const EMPTY_FORM: FormState = { name: '', description: '', price: '', stock: '0', category: '', imageUrl: '' };

function toForm(p: ProductResponse): FormState {
  return {
    name: p.name,
    description: p.description ?? '',
    price: minorToInput(p.price.amount, p.price.decimals),
    stock: String(p.stock),
    category: p.category ?? '',
    imageUrl: p.imageUrl ?? '',
  };
}

function ProductForm({ initial, productId }: { initial: FormState; productId?: number }) {
  const navigate = useNavigate();
  const [form, setForm] = useState(initial);
  const [error, setError] = useState<unknown>(null);
  const [submitting, setSubmitting] = useState(false);

  const set = (key: keyof FormState) => (e: { target: { value: string } }) =>
    setForm((f) => ({ ...f, [key]: e.target.value }));

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    const price = parseAmountToMinor(form.price);
    const stock = Number(form.stock);
    const localErrors = [];
    if (price === null) localErrors.push({ field: 'price', message: 'Enter a valid price, e.g. 64.90' });
    if (form.stock.trim() === '' || !Number.isInteger(stock) || stock < 0) {
      localErrors.push({ field: 'stock', message: 'Must be a whole number, 0 or more' });
    }
    if (localErrors.length) {
      setError(
        new ApiRequestError({
          timestamp: new Date().toISOString(),
          status: 0,
          error: 'Validation',
          message: 'Please check the form fields.',
          path: '',
          errors: localErrors,
        }),
      );
      return;
    }
    const body: ProductRequest = {
      name: form.name.trim(),
      description: form.description.trim() || undefined,
      price: price!,
      stock,
      category: form.category.trim() || undefined,
      imageUrl: form.imageUrl.trim() || undefined,
    };
    setSubmitting(true);
    setError(null);
    try {
      if (productId) await productsApi.update(productId, body);
      else await productsApi.create(body);
      navigate('/admin/products');
    } catch (err) {
      setError(err);
      setSubmitting(false);
    }
  }

  return (
    <form className="form admin-form" onSubmit={onSubmit} noValidate>
      <label className="field">
        Name
        <input required maxLength={120} value={form.name} onChange={set('name')} />
      </label>
      <label className="field">
        Description
        <textarea maxLength={1000} rows={3} value={form.description} onChange={set('description')} />
      </label>
      <div className="form-row">
        <label className="field">
          Price (USD)
          <input inputMode="decimal" required value={form.price} onChange={set('price')} placeholder="64.90" />
        </label>
        <label className="field">
          Stock
          <input type="number" min={0} step={1} required value={form.stock} onChange={set('stock')} />
        </label>
      </div>
      <label className="field">
        Category
        <input maxLength={60} value={form.category} onChange={set('category')} placeholder="bouquets" />
      </label>
      <label className="field">
        Image URL
        <input type="url" maxLength={500} value={form.imageUrl} onChange={set('imageUrl')} placeholder="https://…" />
      </label>
      <ErrorMessage error={error} />
      <div className="form-row">
        <button type="submit" className="btn btn-primary" disabled={submitting}>
          {submitting ? 'Saving…' : 'Save'}
        </button>
        <Link to="/admin/products" className="btn btn-secondary">
          Cancel
        </Link>
      </div>
    </form>
  );
}

export function NewProductPage() {
  return (
    <Page>
      <Link to="/admin/products" className="back-link">
        ← Back to products
      </Link>
      <h1>New product</h1>
      <ProductForm initial={EMPTY_FORM} />
    </Page>
  );
}

export function EditProductPage() {
  const id = Number(useParams().id);
  const { data, error, loading, reload } = useAsync((signal) => productsApi.get(id, signal), [id]);
  return (
    <Page>
      <Link to="/admin/products" className="back-link">
        ← Back to products
      </Link>
      <h1>Edit product</h1>
      {loading && <Loading label="Loading product…" />}
      <ErrorMessage error={error} onRetry={reload} />
      {data && !loading && <ProductForm key={data.id} initial={toForm(data)} productId={data.id} />}
    </Page>
  );
}
