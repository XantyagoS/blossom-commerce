# Blossom Commerce — Frontend

Interfaz web de la tienda de flores, con React 18, TypeScript, Vite y React Router 6.

## Requisitos

- Node.js 20 o superior y npm 10 o superior.
- El backend en marcha en `http://localhost:8080` (ver [`../backend/README.md`](../backend/README.md)).

También se puede ejecutar sin Node con Docker: `docker compose up --build` en la raíz levanta la base de datos,
el backend y este frontend (build servido por nginx en http://localhost:5173, que redirige `/api` al backend;
ver `Dockerfile` y `nginx.conf`).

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

La interfaz parte de la estructura del diseño `Marketplace.dc.html` (Claude Design), con textos en inglés, y toma
el estilo visual de Blossom (blossom.com): textos azul marino (`#001d3d`), acento coral (`#dc634b`), fondos
`#f3f6f9`, bordes suaves (`#e0e6ed`), tarjetas redondeadas y botones negros en forma de píldora. La tipografía es
DM Sans (Google Fonts). Los colores están como variables CSS al inicio de `src/index.css`. El logo está en
`src/assets/blossom-logo.png`.
Los productos sin `imageUrl`, o cuya imagen no carga, muestran una ilustración por defecto
(`src/assets/product-placeholder.svg`).

Diferencias con el diseño, impuestas por el API:

- "Place order" lleva a un checkout que pide la dirección de envío, obligatoria en el backend.
- Pantallas que el diseño no incluye, hechas con el mismo estilo: checkout, detalle y pago del pedido,
  administración y paginación.

## Funciones

| Ruta                       | Acceso   | Contenido                                                 |
|----------------------------|----------|-----------------------------------------------------------|
| `/`                        | Público  | Catálogo con búsqueda, filtros por categoría y rango de precio, orden y paginación |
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
├── components/  # Layout, AddToCart, estados de carga / vacío / error, paginación, errores de campo
├── lib/         # formato de dinero y fechas, validación de formularios, hook useAsync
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
- **Validación de formularios:** login, registro, checkout, producto y filtro de precio se validan en el
  cliente antes de enviar (`lib/validation.ts`), con las mismas reglas que el backend: email válido,
  contraseña de 8 a 72 caracteres, campos obligatorios y longitudes máximas, precio positivo con hasta 2
  decimales, stock entero y URL `http(s)`. Los errores aparecen bajo cada campo (`aria-invalid`) desde el
  primer envío y se recalculan al escribir. El backend sigue validando y sus errores se muestran igual.
- **Filtros del catálogo:** búsqueda, categoría, rango de precio y orden viven en la URL. El precio se escribe
  en dólares y se envía en centavos (`minPrice`, `maxPrice`); un rango inválido no se aplica. Las categorías
  vienen de `GET /api/products/categories`.

## Pruebas

- `src/api/services.test.ts`: cliente HTTP (token, `ApiError`, 401, errores de red, 204) y rutas y cuerpos de
  cada servicio.
- `src/lib/format.test.ts`: formato y conversión de importes.
- `src/auth/auth.test.tsx`: login, registro, logout, expiración por 401 y por `expiresAt`, y rutas por rol,
  renderizando la app completa con `fetch` simulado.
- `src/lib/validation.test.ts`: reglas de validación de cada formulario.
- `src/components/ProductImage.test.tsx`: imagen del producto o, si falta o no carga, la imagen por defecto.
- `src/pages/forms.test.tsx`: los formularios no se envían con datos inválidos y marcan el campo, y el catálogo
  carga las categorías, filtra por rango de precio en centavos y combina búsqueda y precio escritos seguidos.
