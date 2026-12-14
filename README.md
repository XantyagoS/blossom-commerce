# Blossom Commerce

Technical assessment: an online flower shop with a **Java (Spring Boot) backend** and a
**React (Vite + TypeScript) frontend**.

Customers can register, browse the catalog (search by name, filter by category and price range), manage a
cart, place orders and pay them (simulated). Admins can create, edit and delete products.

## Structure

```
blossom-commerce/
├── docker-compose.yml   # PostgreSQL + backend + frontend
├── .env.example         # Environment variables (copy to .env)
├── frontend/            # React 18 + TypeScript + Vite + React Router
└── backend/             # Java 21 + Spring Boot 3 + Maven
```

| Part     | Stack                                                                    | Details                                    |
|----------|--------------------------------------------------------------------------|--------------------------------------------|
| Backend  | Spring Boot, Spring Security (JWT), JPA, Flyway, PostgreSQL / H2, springdoc, JaCoCo | [backend/README.md](backend/README.md) |
| Frontend | React, TypeScript, Vite, React Router, native `fetch`, Vitest + Testing Library, nginx | [frontend/README.md](frontend/README.md) |

## Quick start

Requirements: Docker with Docker Compose.

**1. Start everything.** Copy the environment file, then set `POSTGRES_PASSWORD`, `JWT_SECRET` and
`ADMIN_PASSWORD` in `.env` (and `POSTGRES_PORT`, `BACKEND_PORT` or `FRONTEND_PORT` if a port is taken). The admin
account uses `ADMIN_EMAIL`, `admin@blossom.local` by default:

```bash
cp .env.example .env
docker compose up --build
```

- Web app: http://localhost:5173 (nginx serves the build and proxies `/api` to the backend)
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html

The database schema is created by Flyway migrations, and an empty database is seeded with 30 sample products.
Stop with `docker compose down`; add `-v` to also delete the database.

> A database volume created before the Flyway migrations were added is not compatible. Recreate it once with
> `docker compose down -v && docker compose up --build`.

**2. Try it.**

- Create a customer account with **Create account**, filter the catalog, add products to the cart, place an
  order and pay it.
- Log in with `ADMIN_EMAIL` / `ADMIN_PASSWORD` to see **Admin** in the header and manage products.
  Public registration only creates customers.

### Frontend in development mode

To work on the frontend with hot reload, run the Vite dev server instead of the `frontend` container
(Node.js 20+). Stop that container first, or set another `FRONTEND_PORT`, since both use port 5173:

```bash
docker compose up --build postgres backend
cd frontend
npm install
npm run dev
```

Vite proxies `/api` to the backend on port 8080.

### Without Docker

The backend can also run on the JVM with an in-memory H2 database and no `.env`:

```bash
cd backend
mvn spring-boot:run
```

In that mode no admin account exists unless `ADMIN_EMAIL` and `ADMIN_PASSWORD` are set, and tokens stop
working after a restart. See [backend/README.md](backend/README.md).

## API documentation

The full, interactive reference is **Swagger UI** at http://localhost:8080/swagger-ui.html (OpenAPI JSON at
`/v3/api-docs`): every request, response, error and access rule, with an **Authorize** button for the token.
Summary:

| Method | Path                              | Access   | Description                                                        |
|--------|-----------------------------------|----------|--------------------------------------------------------------------|
| POST   | `/api/auth/register`              | Public   | Register a customer account; returns an access token               |
| POST   | `/api/auth/login`                 | Public   | Log in; returns an access token                                    |
| GET    | `/api/auth/me`                    | Signed in | Current user                                                      |
| GET    | `/api/products`                   | Public   | List products: `q`, `category`, `minPrice`, `maxPrice`, `page`, `size`, `sort` |
| GET    | `/api/products/categories`        | Public   | Distinct categories                                                |
| GET    | `/api/products/{id}`              | Public   | Get a product                                                      |
| POST   | `/api/products`                   | ADMIN    | Create a product                                                   |
| PUT    | `/api/products/{id}`              | ADMIN    | Replace a product                                                  |
| DELETE | `/api/products/{id}`              | ADMIN    | Delete a product (existing orders keep their copy)                 |
| GET    | `/api/cart`                       | Signed in | Get my cart                                                       |
| POST   | `/api/cart/items`                 | Signed in | Add a product to my cart                                          |
| PUT    | `/api/cart/items/{productId}`     | Signed in | Change the quantity of an item                                    |
| DELETE | `/api/cart/items/{productId}`     | Signed in | Remove an item                                                    |
| DELETE | `/api/cart/items`                 | Signed in | Empty my cart                                                     |
| POST   | `/api/orders`                     | Signed in | Place an order with one or more products (from the cart, or `items`) |
| GET    | `/api/orders`                     | Signed in | Order history: my orders (admins: all, optional `email` filter)   |
| GET    | `/api/orders/{id}`                | Signed in | Get an order                                                      |
| POST   | `/api/orders/{id}/payment`        | Signed in | Pay one of my orders (simulated, `CREATED` → `PAID`)              |
| GET    | `/api/health`                     | Public   | Health check                                                       |

Amounts are integers in cents. Errors share one JSON body (`ApiError`). Send the token as
`Authorization: Bearer <accessToken>`.

## Demo

Screenshots of the complete flow, taken from the app running with `docker compose up --build`
(all in [`docs/screenshots`](docs/screenshots)):

| Step | Screenshot |
|------|------------|
| 1. Registration | ![Registration](docs/screenshots/01-register.png) |
| 2. Login | ![Login](docs/screenshots/02-login.png) |
| 3. Product listing (30 products, paginated) | ![Product listing](docs/screenshots/03-product-list.png) |
| 4. Search by name and price range (`bouquet`, up to $65) | ![Product search](docs/screenshots/04-product-search.png) |
| 5. Product detail, add to cart | ![Product detail](docs/screenshots/05-product-detail.png) |
| 6. Cart | ![Cart](docs/screenshots/06-cart.png) |
| 7. Checkout with shipping address | ![Checkout](docs/screenshots/07-checkout.png) |
| 8. Order created (`CREATED`) | ![Order created](docs/screenshots/08-order-created.png) |
| 9. Simulated payment (`PAID`) | ![Order paid](docs/screenshots/09-order-paid.png) |
| 10. Order history | ![Order history](docs/screenshots/10-order-history.png) |
| 11. API documentation (Swagger UI) | ![Swagger UI](docs/screenshots/11-swagger.png) |

## Tests

```bash
cd backend
mvn verify      # tests + JaCoCo coverage report and check (minimum 80% of lines)
```

```bash
cd frontend
npm test
```

- **Backend:** 109 tests: unit tests with JUnit 5 and Mockito, and integration tests with MockMvc on H2 (same
  Flyway schema as PostgreSQL). **Coverage: 91.4% of lines and 85.0% of branches** (JaCoCo). The build fails
  below 80%; the HTML report is in `backend/target/site/jacoco/index.html`.
- **Frontend:** 43 tests with Vitest and Testing Library and a mocked `fetch`. They cover the HTTP client and
  services, money formatting, form validation, catalog filters, the default product image and the authentication flow (login, register,
  logout, token expiry, role-protected routes).

## Notes

- **Money** travels as integer cents (`{"amount": 6490, "currency": "USD", "decimals": 2}`). The frontend
  only formats it for display.
- **Errors** use one `ApiError` body (`status`, `message`, field `errors`), which the frontend shows as is.
  Forms are also validated in the browser with the same rules, before anything is sent.
- **Orders** are placed from the cart (the main flow in the UI) or directly with a list of products through
  `POST /api/orders` with `items`. Each line links to its product and keeps a copy of its name and price.
- **Roles** are enforced by the backend (`401` / `403`). The frontend also hides and guards the admin routes.
- **Design:** the frontend implements the `Marketplace.dc.html` design. Where it differs from the design
  (for example a required shipping address), the differences are listed in
  [frontend/README.md](frontend/README.md).

Design decisions are explained in detail in [backend/README.md](backend/README.md#design-decisions) and
[frontend/README.md](frontend/README.md#cómo-está-hecho).

## Theoretical questions

The theoretical questions (Repository pattern, JPA vs Hibernate, React, time planning) are in
[docs/THEORY.md](docs/THEORY.md).

## Challenges encountered

- **Overselling under concurrency.** Two customers can check out the last units at the same time. Stock is
  validated for the whole order before anything is decremented, everything runs in one transaction, and
  optimistic locking (`@Version`) on `Product` makes the second concurrent checkout fail with `409` instead of
  selling stock that no longer exists. The same mechanism on `Order` stops an order from being paid twice.
- **Money without rounding errors.** Floating-point prices drift (`0.1 + 0.2`). Every amount is a `long` in
  cents on the backend and in transit; the frontend converts what the user types to cents with string parsing
  and only formats for display. Decimal JSON values for integer fields are rejected instead of truncated.
- **Orders that must not change, but must stay related to products.** An order has to keep the price paid
  even if the product is edited or deleted later, yet "an order contains products" should still be a real
  relation. Order lines keep a copy of name and price and also a nullable foreign key to the product with
  `ON DELETE SET NULL`.
- **Inheritance without breaking data.** Splitting `User` into `Customer` and `Admin` could have meant a new
  table layout. Using `SINGLE_TABLE` with the existing `role` column as the discriminator kept the schema and
  the JWT roles unchanged.
- **Moving from `ddl-auto` to Flyway.** Letting Hibernate create the schema is fast at first but gives no
  control over constraints, indexes or changes. The schema now lives in versioned migrations that run on both
  PostgreSQL and H2 (PostgreSQL mode), so the tests exercise the production schema, and Hibernate only
  validates it. Databases created before the migrations need to be recreated once.
- **Filters that live in the URL.** Search and price filters are applied while typing, with a short delay.
  Two filters typed in quick succession could overwrite each other, because React Router's updater only sees
  the URL of the render that scheduled it. The catalog now builds every update from the latest URL, and a
  test covers that case.
- **One command for the whole stack.** Serving the built frontend with nginx and proxying `/api` keeps a
  single origin (no CORS) like the Vite dev server. Along the way, the container healthcheck failed because
  `localhost` resolved to IPv6 inside Alpine while nginx listened on IPv4 only; it now targets `127.0.0.1`.
