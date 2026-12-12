# Blossom Commerce — Frontend

Interfaz web de la tienda de flores, con React 18, TypeScript, Vite y React Router 6.

## Requisitos

- Node.js 20 o superior y npm 10 o superior.
- El backend en marcha en `http://localhost:8080` (ver [`../backend/README.md`](../backend/README.md)).

## Comandos

| Comando              | Qué hace                                                    |
|----------------------|-------------------------------------------------------------|
| `npm install`        | Instala las dependencias                                    |
| `npm run dev`        | Servidor de desarrollo en http://localhost:5173             |
| `npm run build`      | Comprueba los tipos y genera el build de producción en `dist/` |
| `npm run preview`    | Sirve `dist/`                                               |
| `npm test`           | Pruebas (Vitest + Testing Library), una pasada              |
| `npm run test:watch` | Pruebas en modo observación                                 |

En desarrollo, Vite redirige `/api` a `http://localhost:8080` (ver `vite.config.ts`), así que no hace falta CORS.

## Variables de entorno

| Variable            | Por defecto | Uso                                                                                                        |
|---------------------|-------------|------------------------------------------------------------------------------------------------------------|
| `VITE_API_BASE_URL` | *(vacía)*   | URL base del backend, p. ej. `https://api.example.com`. Vacía: rutas relativas `/api/...` (proxy de Vite). |

Si la defines con otro origen, añádelo a `CORS_ALLOWED_ORIGINS` en el backend. Puedes ponerla en un archivo
`.env.local` dentro de `frontend/`.

## Diseño

La interfaz implementa el diseño `Marketplace.dc.html` (Claude Design): monocromo, tipografía Nunito, bordes de
1px y textos en inglés. El logo está en `src/assets/blossom-logo.png` y los estilos en `src/index.css`.

Diferencias con el diseño, impuestas por el API:

- No hay filtros de precio mínimo y máximo (el API no los admite); en su lugar se puede ordenar.
- "Place order" lleva a un checkout que pide la dirección de envío, obligatoria en el backend.
- Pantallas que el diseño no incluye, hechas con el mismo estilo: checkout, detalle y pago del pedido,
  administración y paginación.

## Funciones

| Ruta                       | Acceso   | Contenido                                                 |
|----------------------------|----------|-----------------------------------------------------------|
| `/`                        | Público  | Catálogo con búsqueda, filtro por categoría, orden y paginación |
| `/products/:id`            | Público  | Detalle del producto y añadir al carrito                  |
| `/login`, `/register`      | Público  | Inicio de sesión y registro de cliente                    |
| `/cart`                    | Sesión   | Cambiar cantidades, eliminar ítems y vaciar el carrito    |
| `/checkout`                | Sesión   | Crear el pedido con la dirección de envío                 |
| `/orders`, `/orders/:id`   | Sesión   | Pedidos del usuario, detalle y pago simulado (CREATED → PAID) |
| `/admin/products[...]`     | ADMIN    | Crear, editar y eliminar productos                        |

Para usar la administración, arranca el backend con `ADMIN_EMAIL` y `ADMIN_PASSWORD` e inicia sesión con esa cuenta.

## Cómo está hecho

```
src/
├── api/         # client.ts (fetch tipado, token, ApiError), services.ts, types.ts (DTO del OpenAPI)
├── auth/        # AuthContext (sesión, expiración, 401) y guardas RequireAuth / RequireAdmin
├── cart/        # CartContext: carrito del usuario y contador de la cabecera
├── components/  # Layout, AddToCart, estados de carga / vacío / error, paginación
├── lib/         # formato de dinero y fechas, hook useAsync
└── pages/       # catálogo, auth, carrito y checkout, pedidos, admin/
```

- **Sesión:** el token JWT, su `expiresAt` y el usuario se guardan en `localStorage` (`blossom.session`) y se
  envían como `Authorization: Bearer`. La sesión se cierra y se redirige a `/login?expired=1` cuando llega
  `expiresAt` o cuando el backend responde `401` a una petición con token. Un `401` sin token (credenciales
  incorrectas) solo muestra el error.
- **Errores:** cualquier respuesta no exitosa se convierte en `ApiRequestError` con el cuerpo `ApiError` del
  backend. Las pantallas muestran su `message` y los errores por campo (`errors`).
- **Dinero:** los importes viajan como enteros en centavos (`Money`). Solo se formatean al mostrarlos
  (`formatMoney`). El formulario de producto convierte el precio escrito a centavos sin coma flotante, y el
  pago envía el `total.amount` exacto del pedido.
- **Roles:** la navegación y las rutas de administración se ocultan y protegen en el cliente. El backend
  valida igualmente el rol (`403`).
- **Categorías:** el API no tiene un endpoint de categorías. El filtro las obtiene de una página amplia del
  catálogo (`size=100`).

## Pruebas

- `src/api/services.test.ts`: cliente HTTP (token, `ApiError`, 401, errores de red, 204) y rutas y cuerpos de
  cada servicio.
- `src/lib/format.test.ts`: formato y conversión de importes.
- `src/auth/auth.test.tsx`: login, registro, logout, expiración por 401 y por `expiresAt`, y rutas por rol,
  renderizando la app completa con `fetch` simulado.
