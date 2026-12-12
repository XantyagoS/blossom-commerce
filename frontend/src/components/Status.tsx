import { useEffect, useState, type ReactNode } from 'react';
import defaultProductImage from '../assets/product-placeholder.svg';
import { ApiRequestError } from '../api/client';

export function Loading({ label = 'Loading…' }: { label?: string }) {
  return (
    <p className="status-loading" role="status" aria-live="polite">
      {label}
    </p>
  );
}

export function Empty({ children }: { children: ReactNode }) {
  return <div className="empty">{children}</div>;
}

export function errorMessage(error: unknown): string {
  if (error instanceof ApiRequestError) return error.message;
  if (error instanceof Error) return error.message;
  return 'Something went wrong.';
}

/** Muestra un ApiError del backend: mensaje y, si los hay, errores por campo. */
export function ErrorMessage({ error, onRetry }: { error: unknown; onRetry?: () => void }) {
  if (!error) return null;
  const fields = error instanceof ApiRequestError ? error.fieldErrors : [];
  return (
    <div className="notice notice-error" role="alert">
      <p>{errorMessage(error)}</p>
      {fields.length > 0 && (
        <ul>
          {fields.map((f) => (
            <li key={f.field + f.message}>
              <strong>{f.field}</strong>: {f.message}
            </li>
          ))}
        </ul>
      )}
      {onRetry && (
        <button type="button" className="btn btn-secondary" onClick={onRetry}>
          Try again
        </button>
      )}
    </div>
  );
}

export function Notice({ children }: { children: ReactNode }) {
  return (
    <div className="notice" role="status">
      {children}
    </div>
  );
}

export function Pagination({
  page,
  totalPages,
  onChange,
}: {
  page: number;
  totalPages: number;
  onChange: (page: number) => void;
}) {
  if (totalPages <= 1) return null;
  return (
    <nav className="pagination" aria-label="Pagination">
      <button type="button" className="btn btn-secondary" disabled={page <= 0} onClick={() => onChange(page - 1)}>
        ← Previous
      </button>
      <span aria-current="page">
        Page {page + 1} of {totalPages}
      </span>
      <button
        type="button"
        className="btn btn-secondary"
        disabled={page >= totalPages - 1}
        onClick={() => onChange(page + 1)}
      >
        Next →
      </button>
    </nav>
  );
}

/** Imagen del producto o, si no hay, el rayado del diseño. */
/**
 * Imagen del producto. Si no tiene imageUrl o la imagen no carga, muestra la ilustración por defecto.
 */
export function ProductImage({ src, alt, className = '' }: { src: string | null; alt: string; className?: string }) {
  const [failed, setFailed] = useState(false);
  // Al cambiar de producto se vuelve a intentar con su imagen.
  useEffect(() => setFailed(false), [src]);
  const useDefault = !src || failed;
  return (
    <div className={`product-image ${className}`.trim()}>
      <img
        src={useDefault ? defaultProductImage : src}
        alt={alt}
        loading="lazy"
        data-default={useDefault || undefined}
        onError={useDefault ? undefined : () => setFailed(true)}
      />
    </div>
  );
}

/** Selector de cantidad − n + del diseño. */
export function Stepper({
  value,
  min = 1,
  max,
  onChange,
  disabled,
  label,
  size,
}: {
  value: number;
  min?: number;
  max: number;
  onChange: (value: number) => void;
  disabled?: boolean;
  label: string;
  size?: 'sm';
}) {
  return (
    <div className={`stepper ${size ?? ''}`.trim()} role="group" aria-label={label}>
      <button
        type="button"
        aria-label="Decrease quantity"
        disabled={disabled || value <= min}
        onClick={() => onChange(value - 1)}
      >
        −
      </button>
      <output aria-live="polite">{value}</output>
      <button
        type="button"
        aria-label="Increase quantity"
        disabled={disabled || value >= max}
        onClick={() => onChange(value + 1)}
      >
        +
      </button>
    </div>
  );
}
