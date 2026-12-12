import { useEffect, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { productsApi } from '../api/services';
import AddToCart from '../components/AddToCart';
import { Page } from '../components/Layout';
import { Empty, ErrorMessage, Loading, Pagination, ProductImage } from '../components/Status';
import { formatMoney } from '../lib/format';
import { useAsync } from '../lib/useAsync';

const PAGE_SIZE = 12;
const SEARCH_DEBOUNCE_MS = 300;

// El diseño filtra también por precio mínimo y máximo, pero el API no lo admite: se ofrece el orden en su lugar.
export const SORT_OPTIONS = [
  { value: 'id,ASC', label: 'Featured' },
  { value: 'name,ASC', label: 'Name (A–Z)' },
  { value: 'price,ASC', label: 'Price: low to high' },
  { value: 'price,DESC', label: 'Price: high to low' },
  { value: 'createdAt,DESC', label: 'Newest' },
];

/** El API no expone categorías: se obtienen de una página amplia del catálogo. */
function useCategories(): string[] {
  const [categories, setCategories] = useState<string[]>([]);
  useEffect(() => {
    const controller = new AbortController();
    productsApi
      .list({ size: 100 }, controller.signal)
      .then((page) => {
        const set = new Set(page.content.map((p) => p.category).filter((c): c is string => Boolean(c)));
        setCategories([...set].sort());
      })
      .catch(() => setCategories([]));
    return () => controller.abort();
  }, []);
  return categories;
}

export function CatalogPage() {
  const [params, setParams] = useSearchParams();
  const q = params.get('q') ?? '';
  const category = params.get('category') ?? '';
  const sort = params.get('sort') ?? SORT_OPTIONS[0].value;
  const page = Math.max(0, Number(params.get('page')) || 0);
  const [search, setSearch] = useState(q);
  const categories = useCategories();

  // Si la URL cambia desde fuera (atrás, Clear), el campo se alinea con ella.
  useEffect(() => setSearch(q), [q]);

  const { data, error, loading, reload } = useAsync(
    (signal) => productsApi.list({ q, category, sort, page, size: PAGE_SIZE }, signal),
    [q, category, sort, page],
  );

  function update(next: Record<string, string>) {
    setParams(
      (prev) => {
        const merged = new URLSearchParams(prev);
        for (const [k, v] of Object.entries(next)) {
          if (v) merged.set(k, v);
          else merged.delete(k);
        }
        if (!('page' in next)) merged.delete('page');
        return merged;
      },
      { replace: 'q' in next },
    );
  }

  // Como en el diseño, la búsqueda por nombre se aplica mientras se escribe (con una pequeña espera).
  useEffect(() => {
    const value = search.trim();
    if (value === q) return;
    const timer = window.setTimeout(() => update({ q: value }), SEARCH_DEBOUNCE_MS);
    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search]);

  function clearFilters() {
    setSearch('');
    setParams({});
  }

  const hasFilters = Boolean(q || category || params.get('sort'));

  return (
    <Page>
      <h1>Products</h1>
      <form className="filters" role="search" onSubmit={(e) => e.preventDefault()}>
        <label className="field">
          Name
          <input type="search" value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search…" />
        </label>
        <label className="field">
          Category
          <select value={category} onChange={(e) => update({ category: e.target.value })}>
            <option value="">All</option>
            {categories.map((c) => (
              <option key={c} value={c}>
                {c}
              </option>
            ))}
          </select>
        </label>
        <label className="field">
          Sort by
          <select value={sort} onChange={(e) => update({ sort: e.target.value === SORT_OPTIONS[0].value ? '' : e.target.value })}>
            {SORT_OPTIONS.map((o) => (
              <option key={o.value} value={o.value}>
                {o.label}
              </option>
            ))}
          </select>
        </label>
        <button type="button" className="btn btn-secondary" onClick={clearFilters} disabled={!hasFilters && !search}>
          Clear
        </button>
      </form>

      {loading && !data && <Loading label="Loading products…" />}
      <ErrorMessage error={error} onRetry={reload} />
      {data && (
        <p className="result-label" aria-live="polite">
          {data.totalElements} {data.totalElements === 1 ? 'product' : 'products'}
          {loading && ' · updating…'}
        </p>
      )}
      {data && data.content.length === 0 && (
        <Empty>
          <p>{hasFilters ? 'No products match these filters.' : 'There are no products yet.'}</p>
        </Empty>
      )}
      {data && data.content.length > 0 && (
        <>
          <ul className="product-grid">
            {data.content.map((p) => (
              <li key={p.id} className="product-card">
                <Link to={`/products/${p.id}`} className="image-link" tabIndex={-1} aria-hidden="true">
                  <ProductImage src={p.imageUrl} alt="" />
                </Link>
                <div className="title-row">
                  <Link to={`/products/${p.id}`}>{p.name}</Link>
                  <span>{formatMoney(p.price)}</span>
                </div>
                {p.category && <div className="category">{p.category}</div>}
                <AddToCart product={p} />
              </li>
            ))}
          </ul>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={(n) => update({ page: String(n) })} />
        </>
      )}
    </Page>
  );
}

export function ProductDetailPage() {
  const id = Number(useParams().id);
  const { data: product, error, loading, reload } = useAsync((signal) => productsApi.get(id, signal), [id]);

  return (
    <Page>
      <Link to="/" className="back-link">
        ← Back to products
      </Link>
      {loading && <Loading label="Loading product…" />}
      <ErrorMessage error={error} onRetry={reload} />
      {product && !loading && (
        <article className="product-detail">
          <ProductImage src={product.imageUrl} alt={product.name} />
          <div className="product-info">
            {product.category && <div className="eyebrow">{product.category}</div>}
            <h1>{product.name}</h1>
            <div className="price">{formatMoney(product.price)}</div>
            {product.description && <p className="description">{product.description}</p>}
            <div className="stock">
              {product.stock > 0 ? `Stock: ${product.stock} ${product.stock === 1 ? 'unit' : 'units'}` : 'Out of stock'}
            </div>
            <AddToCart product={product} withQuantity />
          </div>
        </article>
      )}
    </Page>
  );
}
