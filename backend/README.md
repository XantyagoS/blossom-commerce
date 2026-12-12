# Blossom Commerce — Backend

REST API for an online flower shop.

**API reference:** with the app running, open http://localhost:8080/swagger-ui.html (OpenAPI JSON at
`/v3/api-docs`). It documents every endpoint, request, response, error and access rule, and lets you try
them. Use **Authorize** to paste an access token.

## Requirements

### Functional scope

- **Authentication:** customer registration, login with JWT access tokens, and the roles `CUSTOMER`
  and `ADMIN`.
- **Product catalog:** list with pagination, sorting, search by name and filters by category and price
  range; list of categories; get by id. Create, update and delete require `ADMIN`.
- **Shopping cart:** one cart per user. Add items, change quantities, remove items, empty the cart.
- **Orders:** place an order with one or more products, from the cart or from a list of items; list and get
  orders; pay an order (`CREATED` → `PAID`, simulated).

### Prerequisites

- **Docker** with Docker Compose, to run everything with PostgreSQL; or
- **JDK 21 and Maven 3.9+**, to run on the JVM.
  - If several JDKs are installed, point `JAVA_HOME` to 21. With Homebrew:
    `export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`.

## Running

### Option 1: Docker Compose (PostgreSQL)

From the repository root:

```bash
cp .env.example .env        # set POSTGRES_PASSWORD, JWT_SECRET and ADMIN_PASSWORD; change POSTGRES_PORT if 5432 is taken
docker compose up --build   # API on http://localhost:8080, web app on http://localhost:5173
docker compose down         # stop (add -v to also delete the database volume)
```

To start only the database and the API: `docker compose up --build postgres backend`.

### Option 2: Local JVM

```bash
cd backend
mvn spring-boot:run     # http://localhost:8080
mvn test                # unit + integration tests
mvn verify              # tests + JaCoCo coverage check (minimum 80% of lines)
mvn package             # target/blossom-commerce-0.0.1-SNAPSHOT.jar
```

- **Without a `.env` file**, the app uses an in-memory H2 database. The console is at
  http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:blossom`, user `sa`, empty password).
  - No admin account is created unless you set `ADMIN_EMAIL` and `ADMIN_PASSWORD`.
  - A random JWT key is generated on every start, so tokens stop working after a restart.
- **With a `.env` file** in the repository root, the app reads it on startup. The defaults from
  `.env.example` point it at the Compose PostgreSQL, which you can start alone with
  `docker compose up -d postgres`.

On start, Flyway creates or updates the schema. An empty database is then seeded with 30 sample flower
products in four categories, enough for several pages. If `ADMIN_EMAIL` and `ADMIN_PASSWORD` are set, an
admin account is also created.

### Configuration

Values come from environment variables or from the optional `.env` file (see `.env.example`). Real
environment variables take precedence over `.env`.

| Variable               | Default                                                 | Purpose                                            |
|------------------------|---------------------------------------------------------|----------------------------------------------------|
| `DB_URL`               | `jdbc:h2:mem:blossom;DB_CLOSE_DELAY=-1;MODE=PostgreSQL` | JDBC URL; the driver is detected from it           |
| `DB_USERNAME`          | `sa`                                                    | Database user                                      |
| `DB_PASSWORD`          | *(empty)*                                               | Database password                                  |
| `H2_CONSOLE_ENABLED`   | `true`                                                  | H2 web console                                     |
| `JWT_SECRET`           | *(random per start)*                                    | HMAC key for access tokens, at least 32 bytes      |
| `JWT_EXPIRATION`       | `PT2H`                                                  | Access-token lifetime (ISO-8601 duration)          |
| `ADMIN_EMAIL`          | *(empty)*                                               | First admin account, created on startup if missing |
| `ADMIN_PASSWORD`       | *(empty)*                                               | Its password (at least 8 characters)               |
| `ADMIN_NAME`           | `Store Admin`                                           | Its display name                                   |
| `SEED_ENABLED`         | `true`                                                  | Load sample products into an empty database        |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173`                                 | Comma-separated allowed origins                    |

Docker Compose also uses `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT`,
`BACKEND_PORT` and `FRONTEND_PORT`. It requires `JWT_SECRET`, so tokens survive container restarts.

## How it is built

Java 21 · Spring Boot 3.3 · Spring Web · Spring Security (OAuth2 resource server, JWT) · Spring Data JPA /
Hibernate · Flyway · PostgreSQL and H2 · Bean Validation · springdoc-openapi · JUnit 5, Mockito and MockMvc ·
JaCoCo · Maven · Docker.

### Layers

```
com.blossom.commerce
├── controller   # REST endpoints and OpenAPI annotations; no business logic
├── service      # Business rules, ownership checks and transactions; return DTOs
├── repository   # Spring Data JPA interfaces
├── dto          # Request/response records with Bean Validation
├── model        # JPA entities, their base classes and StoreCurrency
├── security     # JWT issuing and validation, access rules, JSON 401/403 responses
├── exception    # Domain exceptions and GlobalExceptionHandler (uniform ApiError body)
└── config       # CORS, OpenAPI, clock, sample data and admin account
```

A request goes from the controller to a service, which applies the rules inside a transaction. The service
uses repositories and maps entities to DTOs, so entities never leave the service layer.
`open-in-view` is disabled.

### Design decisions

- **Stateless JWT authentication** (HS256) through Spring Security's resource server support.
  - Passwords are hashed with BCrypt.
  - Login answers the same way, in the same time, whether the email is unknown or the password is wrong,
    so it does not reveal which emails are registered.
- **Roles:** public registration always creates `CUSTOMER` accounts. The only way to get an `ADMIN`
  account is through `ADMIN_EMAIL`/`ADMIN_PASSWORD`.
- **Ownership:** carts and orders belong to a user. Services check ownership and answer `404` for someone
  else's order, so its existence is not revealed.
- **Money as integers:** every amount is a `long` number of minor units (cents). The currency (USD) and its
  decimal digits (2) are fixed in code in `model/StoreCurrency`. This avoids floating-point rounding, and
  fractional input is rejected instead of truncated.
- **Stock** is validated when items are added or changed, but it is only decremented at checkout.
  - Checkout runs in a single transaction: it validates the whole cart, decrements stock, creates the order
    and empties the cart. Either all of it happens or none of it does.
  - Optimistic locking (`@Version`) on `Product` prevents overselling, and on `Order` it prevents paying
    the same order twice.
- **Entity inheritance:**
  - `AuditableEntity` and `UpdatableEntity` are `@MappedSuperclass`es that hold and stamp `createdAt` and
    `updatedAt` for every aggregate (users, products, carts and orders).
  - `User` is abstract, with the subclasses `Customer` and `Admin` mapped with `SINGLE_TABLE`. The `role`
    column is the discriminator, and each subclass answers its own role.
- **Orders with one or more products:** `POST /api/orders` creates the order from the cart, or from `items`
  when the request has them (the cart is then left untouched; repeated products are merged).
- **Order lines link to the product and keep a copy of its name and price.** The link is an optional foreign
  key with `ON DELETE SET NULL`: editing a product never changes existing orders, and deleting it only
  clears `productId` on its lines.
- **Schema managed by Flyway** (`src/main/resources/db/migration`). Hibernate only validates it
  (`ddl-auto: validate`). The same migrations run on PostgreSQL and on H2 in PostgreSQL mode, so tests use the
  production schema.
- **Sorting is limited to a whitelist** of fields per listing (for example, products cannot be sorted by
  `version`). Any other field answers `400` with the allowed ones.
- **Configuration through environment variables** with an optional `.env` file. The JDBC driver is
  inferred from `DB_URL`, so switching databases needs no code changes.

### Tests

- **Unit tests** (`service/*ServiceTest`, `config/*Test`, `model/*Test`) use JUnit 5 and Mockito to cover
  the business rules.
- **Integration tests** (`controller/*Test`) use `@IntegrationTest`: the full Spring context with MockMvc
  on an isolated in-memory H2 database.
  - They cover HTTP contracts, security rules, isolation between users and the OpenAPI document.
  - Each test rolls back, and a local `.env` never affects them.
- **Coverage:** JaCoCo measures **91.4% of lines and 85.0% of branches** (109 tests). `mvn verify` fails
  below 80% of lines; the report is in `target/site/jacoco/index.html`.
