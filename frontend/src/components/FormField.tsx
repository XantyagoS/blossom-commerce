import { useState } from 'react';
import { hasErrors, type FieldErrors } from '../lib/validation';

/**
 * Validación en el cliente: no muestra errores hasta el primer envío y, desde entonces,
 * los recalcula en cada cambio. `check` devuelve si el formulario es válido y, si no,
 * enfoca el primer campo con error (los campos se localizan por su atributo name).
 */
export function useFieldErrors<K extends string>(validate: () => FieldErrors<K>) {
  const [submitted, setSubmitted] = useState(false);
  const errors: FieldErrors<K> = submitted ? validate() : {};

  function check(form: HTMLFormElement): boolean {
    setSubmitted(true);
    const current = validate();
    if (!hasErrors(current)) return true;
    const first = (Object.keys(current) as K[]).find((key) => current[key]);
    const element = first ? form.elements.namedItem(first) : null;
    if (element instanceof HTMLElement) element.focus();
    return false;
  }

  return { errors, check };
}

/** Atributos de accesibilidad de un campo validado: name, aria-invalid y aria-describedby. */
export function fieldProps(name: string, error: string | undefined) {
  return {
    name,
    'aria-invalid': error ? true : undefined,
    'aria-describedby': error ? `${name}-error` : undefined,
  };
}

export function FieldError({ name, error }: { name: string; error: string | undefined }) {
  if (!error) return null;
  return (
    <small id={`${name}-error`} className="field-error">
      {error}
    </small>
  );
}
