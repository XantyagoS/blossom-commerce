/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** URL base del backend. Vacía: se usa el proxy /api de Vite. */
  readonly VITE_API_BASE_URL?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
