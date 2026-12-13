import { useEffect, useRef, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { productsApi } from '../api/services';
import AddToCart from '../components/AddToCart';
import { Page } from '../components/Layout';
import { FieldError, fieldProps } from '../components/FormField';
import { Empty, ErrorMessage, Loading, Pagination, ProductImage } from '../components/Status';
import { formatMoney, parseAmountToMinor } from '../lib/format';
import { useAsync } from '../lib/useAsync';
import { hasErrors, validatePriceRange } from '../lib/validation';

const PAGE_SIZE = 12;
const SEARCH_DEBOUNCE_MS = 300;

export const SORT_OPTIONS = [
  { value: 'id,ASC', label: 'Featured' },
  { value: 'name,ASC', label: 'Name (A–Z)' },
  { value: 'price,ASC', label: 'Price: low to high' },
  { value: 'price,DESC', label: 'Price: high to low' },
  { value: 'createdAt,DESC', label: 'Newest' },
];

function useCategories(): string[] {
  const [categories, setCategories] = useState<string[]>([]);
  useEffect(() => {
    const controller = new AbortController();
    productsApi
      .categories(controller.signal)
      .then(setCategories)
      .catch(() => setCategories([]));
    return () => controller.abort();
  }, []);
  return categories;
}

/** Importe de la URL (en la moneda, p. ej. "20") a centavos para el API; vacío o inválido = sin filtro. */
function toMinor(value: string): number | undefined {
  return value ? (parseAmountToMinor(value) ?? undefined) : undefined;
}

export function CatalogPage() {
  const [params, setParams] = useSearchParams();
  const q = params.get('q') ?? '';
  const category = params.get('category') ?? '';
  const minPrice = params.get('minPrice') ?? '';
  const maxPrice = params.get('maxPrice') ?? '';
  const sort = params.get('sort') ?? SORT_OPTIONS[0].value;
  const page = Math.max(0, Number(params.get('page')) || 0);
  const [search, setSearch] = useState(q);
  const [priceInput, setPriceInput] = useState({ min: minPrice, max: maxPrice });
  const priceErrors = validatePriceRange(priceInput);
  const categories = useCategories();

  // Si la URL cambia desde fuera (atrás, Clear), los campos se alinean con ella.
  useEffect(() => setSearch(q), [q]);
  useEffect(() => setPriceInput({ min: minPrice, max: maxPrice }), [minPrice, maxPrice]);

  const { data, error, loading, reload } = useAsync(
    (signal) =>
      productsApi.list(
        { q, category, minPrice: toMinor(minPrice), maxPrice: toMinor(maxPrice), sort, page, size: PAGE_SIZE },
        signal,
      ),
    [q, category, minPrice, maxPrice, sort, page],
  );

  // Parámetros más recientes de la URL. Los filtros con espera (búsqueda y precio) se aplican desde
  // temporizadores creados en renders anteriores; partir de esta referencia, y no de los parámetros de
  // ese render, evita que un filtro borre el que otro acaba de aplicar.
  const latestParams = useRef(params);
  latestParams.current = params;

  function update(next: Record<string, string>) {
    const merged = new URLSearchParams(latestParams.current);
    for (const [k, v] of Object.entries(next)) {
      if (v) merged.set(k, v);
      else merged.delete(k);
    }
    if (!('page' in next)) merged.delete('page');
    latestParams.current = merged;
    setParams(merged, { replace: 'q' in next });
  }

  // Como en el diseño, la búsqueda por nombre se aplica mientras se escribe (con una pequeña espera).
  useEffect(() => {
    const value = search.trim();
    if (value === q) return;
    const timer = window.setTimeout(() => update({ q: value }), SEARCH_DEBOUNCE_MS);
    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search]);

  // El rango de precio también se aplica al escribir, solo cuando es válido.
  useEffect(() => {
    const min = priceInput.min.trim();
    const max = priceInput.max.trim();
    if ((min === minPrice && max === maxPrice) || hasErrors(validatePriceRange(priceInput))) return;
    const timer = window.setTimeout(() => update({ minPrice: min, maxPrice: max }), SEARCH_DEBOUNCE_MS);
    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [priceInput]);

  function clearFilters() {
    setSearch('');
    setPriceInput({ min: '', max: '' });
    setParams({});
  }

  const hasFilters = Boolean(q || category || minPrice || maxPrice || params.get('sort'));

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
          Min price
          <input
            inputMode="decimal"
            placeholder="0.00"
            value={priceInput.min}
            onChange={(e) => setPriceInput((p) => ({ ...p, min: e.target.value }))}
            {...fieldProps('min', priceErrors.min)}
          />
          <FieldError name="min" error={priceErrors.min} />
        </label>
        <label className="field">
          Max price
          <input
            inputMode="decimal"
            placeholder="Any"
            value={priceInput.max}
            onChange={(e) => setPriceInput((p) => ({ ...p, max: e.target.value }))}
            {...fieldProps('max', priceErrors.max)}
          />
          <FieldError name="max" error={priceErrors.max} />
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
        <button
          type="button"
          className="btn btn-secondary"
          onClick={clearFilters}
          disabled={!hasFilters && !search && !priceInput.min && !priceInput.max}
        >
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
