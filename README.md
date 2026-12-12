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
- **Frontend:** 42 tests with Vitest and Testing Library and a mocked `fetch`. They cover the HTTP client and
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
