# Blossom Commerce — Backend

REST API for an online watch store: authentication, product catalog, shopping cart, checkout and payment.

Java 21 · Spring Boot 3.3 · Spring Security (JWT) · Spring Data JPA · PostgreSQL / H2 · Bean Validation ·
springdoc-openapi · Maven.

**Interactive API docs:** http://localhost:8080/swagger-ui.html (OpenAPI JSON at `/v3/api-docs`).
To try protected endpoints there, click **Authorize** and paste an access token.

## Running

### Option 1: Docker Compose (PostgreSQL)

From the repository root:

```bash
cp .env.example .env        # set POSTGRES_PASSWORD, JWT_SECRET and ADMIN_PASSWORD; change POSTGRES_PORT if 5432 is taken
docker compose up --build   # API on http://localhost:${BACKEND_PORT:-8080}
docker compose down         # stop (add -v to also delete the database volume)
```

### Option 2: Local JVM

Requirements: JDK 21 and Maven 3.9+. If several JDKs are installed, point `JAVA_HOME` to 21. With Homebrew:
`export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`.

```bash
mvn spring-boot:run     # http://localhost:8080
mvn test                # unit + integration tests
mvn package             # target/blossom-commerce-0.0.1-SNAPSHOT.jar
```

- **Without a `.env` file**, the app uses an in-memory H2 database. The H2 console is at
  http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:blossom`, user `sa`, empty password).
  - No admin account is created unless you set `ADMIN_EMAIL` and `ADMIN_PASSWORD`.
  - A random JWT key is generated on every start.
- **With a `.env` file** in the repository root, the app reads it on startup. The defaults from
  `.env.example` point it at the Compose PostgreSQL, which you can start alone with
  `docker compose up -d postgres`.

On first start, an empty database is seeded with 8 sample watches. If `ADMIN_EMAIL` and `ADMIN_PASSWORD`
are set, an admin account is also created.

## Configuration

Values come from environment variables or from the optional `.env` file. Real environment variables take
precedence over `.env`.

| Variable               | Default                                                 | Purpose                                              |
|------------------------|---------------------------------------------------------|------------------------------------------------------|
| `DB_URL`               | `jdbc:h2:mem:blossom;DB_CLOSE_DELAY=-1;MODE=PostgreSQL` | JDBC URL; the driver is detected from it             |
| `DB_USERNAME`          | `sa`                                                    | Database user                                        |
| `DB_PASSWORD`          | *(empty)*                                               | Database password                                    |
| `JPA_DDL_AUTO`         | `update`                                                | Hibernate schema management                          |
| `H2_CONSOLE_ENABLED`   | `true`                                                  | H2 web console                                       |
| `JWT_SECRET`           | *(random per start)*                                    | HMAC key for access tokens, at least 32 bytes        |
| `JWT_EXPIRATION`       | `PT2H`                                                  | Access-token lifetime (ISO-8601 duration)            |
| `ADMIN_EMAIL`          | *(empty)*                                               | First admin account, created on startup if missing   |
| `ADMIN_PASSWORD`       | *(empty)*                                               | Its password (at least 8 characters)                 |
| `ADMIN_NAME`           | `Store Admin`                                           | Its display name                                     |
| `SEED_ENABLED`         | `true`                                                  | Load sample watches into an empty database           |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173`                                 | Comma-separated allowed origins                      |

Docker Compose also uses `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT` and
`BACKEND_PORT` (see `.env.example`). It requires `JWT_SECRET`, so tokens survive container restarts.

PostgreSQL and H2 drivers are bundled. For another database, add its JDBC driver to `pom.xml`
and set the `DB_*` variables.

## Architecture

```
com.blossom.commerce
├── controller   # REST endpoints and OpenAPI annotations (no business logic)
├── service      # Business rules, ownership checks and transactions; return DTOs
├── repository   # Spring Data JPA interfaces
├── dto          # Request/response records with validation
├── model        # JPA entities and StoreCurrency
├── security     # JWT issuing/validation, security rules, 401/403 responses
├── exception    # Domain exceptions and GlobalExceptionHandler
└── config       # CORS, OpenAPI, clock, sample data and admin account
```

Design decisions:

- **Authentication** uses stateless JWT access tokens (HS256) through Spring Security's resource server
  support. Passwords are hashed with BCrypt.
  - Login answers the same `401` whether the email is unknown or the password is wrong, so it does not
    reveal which emails are registered.
- **Roles:** public registration always creates `CUSTOMER` accounts. The only way to get an `ADMIN` account
  is `ADMIN_EMAIL`/`ADMIN_PASSWORD`.
- **Authorization:**
  - Reading the catalog is public; creating, updating and deleting products requires `ADMIN`.
  - Each user has their own cart.
  - Customers can only see and pay their own orders. Someone else's order answers `404`, so its existence
    is not revealed.
  - Admins can see every order.
- **Money as integers.** Every amount is stored as a `long` number of **minor units** (cents): USD 1,299.00
  is stored as `129900`, which avoids floating-point rounding. The currency (USD) and its number of decimal
  digits (2) are fixed in code in `model/StoreCurrency`, not configured through the environment.
  - Requests send plain integers.
  - Responses return a `Money` object: `{"amount": 129900, "currency": "USD", "decimals": 2}`. Display it
    as `amount / 10^decimals`.
  - Fractional numbers such as `1299.99` are rejected with a 400, never truncated.
- **Stock** is validated when items are added or changed, but it is only decremented at checkout.
  - Checkout runs in a single transaction: it validates the whole cart, decrements stock, creates the order
    and empties the cart. Either all of it happens or none of it does.
  - Optimistic locking (`@Version`) on `Product` prevents overselling, and on `Order` it prevents paying
    the same order twice.
- **Order lines keep a copy of the product's name and price.** Editing or deleting a product never changes
  existing orders. Deleting a product also removes it from every cart.
- **Order lifecycle:** `CREATED` (at checkout) → `PAID` (after payment). Payment is simulated: no gateway
  is called and no card data is collected.

## Endpoints

Base URL `http://localhost:8080`. All requests and responses use JSON. Protected endpoints need the header
`Authorization: Bearer <accessToken>`.

Access legend:

- **Public**: no token needed.
- **User**: any signed-in user.
- **Admin**: requires the `ADMIN` role.

### Health

| Method | Path          | Access | Description       |
|--------|---------------|--------|-------------------|
| GET    | `/api/health` | Public | `{"status":"UP"}` |

### Authentication — `/api/auth`

| Method | Path                 | Access | Description                         | Success | Errors   |
|--------|----------------------|--------|-------------------------------------|---------|----------|
| POST   | `/api/auth/register` | Public | Create a `CUSTOMER` account         | 201     | 400, 409 |
| POST   | `/api/auth/login`    | Public | Exchange credentials for a token    | 200     | 400, 401 |
| GET    | `/api/auth/me`       | User   | Current user                        | 200     | 401      |

- Register: `{"name": "Ana Smith", "email": "ana@example.com", "password": "s3cure-passw0rd"}`.
  The password must be 8 to 72 characters.
- Login: `{"email": "ana@example.com", "password": "s3cure-passw0rd"}`.

Both return:

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresAt": "2026-12-12T18:00:00Z",
  "user": { "id": 1, "name": "Ana Smith", "email": "ana@example.com", "role": "CUSTOMER", "createdAt": "..." }
}
```

### Products — `/api/products`

| Method | Path                 | Access | Description       | Success          | Errors             |
|--------|----------------------|--------|-------------------|------------------|--------------------|
| GET    | `/api/products`      | Public | Paginated list    | 200              | 400                |
| GET    | `/api/products/{id}` | Public | Get one product   | 200              | 400, 404           |
| POST   | `/api/products`      | Admin  | Create a product  | 201 + `Location` | 400, 401, 403      |
| PUT    | `/api/products/{id}` | Admin  | Replace a product | 200              | 400, 401, 403, 404 |
| DELETE | `/api/products/{id}` | Admin  | Delete a product  | 204              | 401, 403, 404      |

List parameters (all optional):

- `q`: partial, case-insensitive match on the name.
- `category`: exact category, case-insensitive.
- `page`: zero-based page number.
- `size`: page size; default 20, max 100.
- `sort`: e.g. `price,desc`; default `id,asc`.

Request body for POST and PUT:

```json
{
  "name": "Abyss Diver 300M",               // required, max 120
  "description": "Automatic dive watch",    // optional, max 1000
  "price": 129900,                          // required, integer minor units, > 0
  "stock": 12,                              // required, >= 0
  "category": "diving",                     // optional, max 60
  "imageUrl": "https://..."                 // optional, max 500
}
```

Response:

```json
{
  "id": 1, "name": "Abyss Diver 300M", "description": "Automatic dive watch",
  "price": { "amount": 129900, "currency": "USD", "decimals": 2 },
  "stock": 12, "category": "diving", "imageUrl": null,
  "createdAt": "2026-12-12T15:46:43.930456Z", "updatedAt": "2026-12-12T15:46:43.930456Z"
}
```

Paginated responses (products and orders) use this shape:

```json
{ "content": [ ... ], "page": 0, "size": 20, "totalElements": 8, "totalPages": 1 }
```

### Cart — `/api/cart`

This is the cart of the authenticated user, created the first time it is used. Every operation returns the
updated cart.

| Method | Path                         | Access | Description                                | Success | Errors             |
|--------|------------------------------|--------|--------------------------------------------|---------|--------------------|
| GET    | `/api/cart`                  | User   | Get my cart                                | 200     | 401                |
| POST   | `/api/cart/items`            | User   | Add a product (adds up if already present) | 200     | 400, 401, 404, 409 |
| PUT    | `/api/cart/items/{productId}` | User  | Change an item's quantity                  | 200     | 400, 401, 404, 409 |
| DELETE | `/api/cart/items/{productId}` | User  | Remove an item                             | 200     | 400, 401, 404      |
| DELETE | `/api/cart/items`            | User   | Empty the cart                             | 200     | 401                |

- To add an item, send `{"productId": 1, "quantity": 2}`.
- To change a quantity, send `{"quantity": 3}`.
- Quantities go from 1 to 999.

```json
{
  "id": "28885163-be77-4905-b6c4-2f57bd52f9ee",
  "items": [
    { "productId": 1, "productName": "Abyss Diver 300M", "imageUrl": null,
      "unitPrice": { "amount": 129900, "currency": "USD", "decimals": 2 },
      "quantity": 2,
      "lineTotal": { "amount": 259800, "currency": "USD", "decimals": 2 },
      "availableStock": 12 }
  ],
  "totalItems": 2,
  "subtotal": { "amount": 259800, "currency": "USD", "decimals": 2 },
  "createdAt": "...", "updatedAt": "..."
}
```

The cart always shows the product's current price. An order keeps the price from checkout time.

### Orders — `/api/orders`

| Method | Path                       | Access      | Description                                   | Success          | Errors                  |
|--------|----------------------------|-------------|-----------------------------------------------|------------------|-------------------------|
| POST   | `/api/orders`              | User        | Checkout: create an order from my cart        | 201 + `Location` | 400, 401, 409, 422      |
| GET    | `/api/orders`              | User        | My orders (admins: all orders), newest first  | 200              | 400, 401                |
| GET    | `/api/orders/{id}`         | Owner/Admin | Get one order                                 | 200              | 400, 401, 404           |
| POST   | `/api/orders/{id}/payment` | Owner       | Pay an order (`CREATED` → `PAID`)             | 200              | 400, 401, 404, 409, 422 |

Checkout body. The customer's name and email come from the account:

```json
{ "shippingAddress": "1 Main St, Springfield" }   // required, max 300
```

Payment body:

```json
{
  "method": "CREDIT_CARD",   // CREDIT_CARD | DEBIT_CARD | BANK_TRANSFER | CASH_ON_DELIVERY
  "amount": 259800           // minor units; must equal the order total
}
```

- If `amount` does not match the order total, the API returns **422**.
- If the order is not in `CREATED` status (for example, it is already paid), the API returns **409**.
- Someone else's order answers **404**.

List filters: `email` (admins only, case-insensitive), `page`, `size` and `sort`.

Order response (`payment` is `null` until the order is paid):

```json
{
  "id": 1, "status": "PAID", "customerId": 1,
  "customerName": "Ana Smith", "customerEmail": "ana@example.com", "shippingAddress": "1 Main St, Springfield",
  "items": [
    { "productId": 1, "productName": "Abyss Diver 300M",
      "unitPrice": { "amount": 129900, "currency": "USD", "decimals": 2 },
      "quantity": 2,
      "lineTotal": { "amount": 259800, "currency": "USD", "decimals": 2 } }
  ],
  "totalItems": 2,
  "total": { "amount": 259800, "currency": "USD", "decimals": 2 },
  "payment": { "method": "CREDIT_CARD", "reference": "PAY-779E8AA22E41413C", "paidAt": "..." },
  "createdAt": "..."
}
```

## Errors

Every error uses the same body:

```json
{
  "timestamp": "2026-12-12T15:25:01.658Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Request contains invalid data",
  "path": "/api/products",
  "errors": [
    { "field": "name", "message": "name is required" },
    { "field": "price", "message": "price must be greater than 0" }
  ]
}
```

`errors` only appears for validation failures.

| Status | When                                                                                           |
|--------|------------------------------------------------------------------------------------------------|
| 400    | Validation failed, malformed JSON, wrong type (e.g. decimal price), bad parameter or sort field |
| 401    | Missing, invalid or expired token; wrong login credentials                                     |
| 403    | Signed in without the required role (e.g. a customer changing the catalog)                     |
| 404    | Unknown product, order or cart item; someone else's order; unknown route                       |
| 405    | HTTP method not supported                                                                      |
| 409    | Email already registered, insufficient stock, order not payable in its status, concurrent edit |
| 415    | `Content-Type` other than `application/json`                                                   |
| 422    | Checkout with an empty cart, or payment amount different from the order total                 |
| 500    | Unexpected error (logged; details are not exposed)                                             |

## End-to-end example with curl

```bash
json() { python3 -c "import sys,json;print(json.load(sys.stdin)$1)"; }

# Customer: register (or log in) and keep the token
TOKEN=$(curl -s -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Ana Smith","email":"ana@example.com","password":"s3cure-passw0rd"}' | json '["accessToken"]')
AUTH="Authorization: Bearer $TOKEN"

# Public catalog
curl 'localhost:8080/api/products?q=diver&sort=price,desc'

# Cart
curl -X POST localhost:8080/api/cart/items -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":2}'
curl -X PUT localhost:8080/api/cart/items/1 -H "$AUTH" -H 'Content-Type: application/json' -d '{"quantity":1}'
curl localhost:8080/api/cart -H "$AUTH"

# Checkout and payment
ORDER=$(curl -s -X POST localhost:8080/api/orders -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"shippingAddress":"1 Main St, Springfield"}')
ORDER_ID=$(echo "$ORDER" | json '["id"]'); TOTAL=$(echo "$ORDER" | json '["total"]["amount"]')
curl -X POST localhost:8080/api/orders/$ORDER_ID/payment -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"method\":\"CREDIT_CARD\",\"amount\":$TOTAL}"
curl localhost:8080/api/orders -H "$AUTH"

# Admin (credentials from ADMIN_EMAIL / ADMIN_PASSWORD): manage the catalog
ADMIN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"admin@blossom.local","password":"<ADMIN_PASSWORD>"}' | json '["accessToken"]')
curl -X POST localhost:8080/api/products -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' \
  -d '{"name":"Ocean Diver 200M","price":79900,"stock":10,"category":"diving"}'
```

## Tests

- **Unit tests** (`service/*ServiceTest`, `config/*Test`) use JUnit 5 and Mockito. They cover registration
  and login, carts, checkout, money arithmetic, payment transitions, order ownership and admin bootstrap.
- **Integration tests** (`controller/*Test`) use `@IntegrationTest`: `@SpringBootTest` with MockMvc on an
  isolated in-memory H2 database.
  - Tokens come from the `TestUsers` helper.
  - They cover 401/403 rules, user isolation, expired tokens and the OpenAPI document.
  - Each test rolls back, and a local `.env` never affects them.
