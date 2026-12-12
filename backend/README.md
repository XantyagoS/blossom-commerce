# Blossom Commerce — Backend

REST API for an online watch store: product catalog, shopping cart, checkout and payment.

Java 21 · Spring Boot 3.3 · Spring Data JPA · PostgreSQL / H2 · Bean Validation · springdoc-openapi · Maven.

**Interactive API docs:** http://localhost:8080/swagger-ui.html (OpenAPI JSON at `/v3/api-docs`).

## Running

### Option 1: Docker Compose (PostgreSQL)

From the repository root:

```bash
cp .env.example .env        # set POSTGRES_PASSWORD; change POSTGRES_PORT if 5432 is taken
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
- **With a `.env` file** in the repository root, the app reads it on startup. The defaults from
  `.env.example` point it at the Compose PostgreSQL, which you can start alone with
  `docker compose up -d postgres`.

On first start, an empty database is seeded with 8 sample watches.

## Configuration

Values come from environment variables or from the optional `.env` file. Real environment variables take
precedence over `.env`.

| Variable                | Default                                                 | Purpose                                     |
|-------------------------|---------------------------------------------------------|---------------------------------------------|
| `DB_URL`                | `jdbc:h2:mem:blossom;DB_CLOSE_DELAY=-1;MODE=PostgreSQL` | JDBC URL; the driver is detected from it    |
| `DB_USERNAME`           | `sa`                                                    | Database user                               |
| `DB_PASSWORD`           | *(empty)*                                               | Database password                           |
| `JPA_DDL_AUTO`          | `update`                                                | Hibernate schema management                 |
| `H2_CONSOLE_ENABLED`    | `true`                                                  | H2 web console                              |
| `APP_CURRENCY`          | `USD`                                                   | ISO 4217 store currency                     |
| `APP_CURRENCY_DECIMALS` | ISO default for the currency                            | Minor-unit digits (0–4)                     |
| `SEED_ENABLED`          | `true`                                                  | Load sample watches into an empty database  |
| `CORS_ALLOWED_ORIGINS`  | `http://localhost:5173`                                 | Comma-separated allowed origins             |

Docker Compose also uses `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT` and
`BACKEND_PORT` (see `.env.example`).

PostgreSQL and H2 drivers are bundled. For another database, add its JDBC driver to `pom.xml`
and set the `DB_*` variables.

## Architecture

```
com.blossom.commerce
├── controller   # REST endpoints and OpenAPI annotations (no business logic)
├── service      # Business rules and transactions; return DTOs
├── repository   # Spring Data JPA interfaces
├── dto          # Request/response records with validation
├── model        # JPA entities
├── exception    # Domain exceptions and GlobalExceptionHandler
└── config       # Currency, CORS, OpenAPI, clock and sample data
```

Design decisions:

- **Money as integers.** Every amount is stored as a `long` number of **minor units**: USD 1,299.00 is
  stored as `129900`, which avoids floating-point rounding. The store currency comes from `APP_CURRENCY`,
  and its decimals default to the ISO 4217 value (USD = 2, JPY = 0).
  - Requests send plain integers.
  - Responses return a `Money` object: `{"amount": 129900, "currency": "USD", "decimals": 2}`. Display it
    as `amount / 10^decimals`.
  - Fractional numbers such as `1299.99` are rejected with a 400, never truncated.
  - Each order stores its own currency and decimals, so later configuration changes do not alter it.
- **Carts are identified by a UUID**, not a sequential id, so nobody can guess another person's cart.
  The API has no authentication.
- **Stock** is validated when items are added or changed, but it is only decremented at checkout.
  - Checkout runs in a single transaction: it validates the whole cart, decrements stock, creates the order
    and empties the cart. Either all of it happens or none of it does.
  - Optimistic locking (`@Version`) on `Product` prevents overselling, and on `Order` it prevents paying
    the same order twice.
- **Order lines keep a copy of the product's name and price.** Editing or deleting a product never changes
  existing orders.
- **Order lifecycle:** `CREATED` (at checkout) → `PAID` (after payment). Payment is simulated: no gateway
  is called and no card data is collected.
- Deleting a product removes it from every cart.

## Endpoints

Base URL `http://localhost:8080`. All requests and responses use JSON. For the full schemas and to try
requests, use Swagger UI.

### Health

| Method | Path          | Description        |
|--------|---------------|--------------------|
| GET    | `/api/health` | `{"status":"UP"}`  |

### Products — `/api/products`

| Method | Path                 | Description            | Success          | Errors        |
|--------|----------------------|------------------------|------------------|---------------|
| GET    | `/api/products`      | Paginated list         | 200              | 400           |
| GET    | `/api/products/{id}` | Get one product        | 200              | 400, 404      |
| POST   | `/api/products`      | Create a product       | 201 + `Location` | 400           |
| PUT    | `/api/products/{id}` | Replace a product      | 200              | 400, 404, 409 |
| DELETE | `/api/products/{id}` | Delete a product       | 204              | 404           |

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

### Cart — `/api/carts`

| Method | Path                                    | Description                                | Success          | Errors        |
|--------|-----------------------------------------|--------------------------------------------|------------------|---------------|
| POST   | `/api/carts`                            | Create an empty cart                       | 201 + `Location` | —             |
| GET    | `/api/carts/{cartId}`                   | Get a cart                                 | 200              | 400, 404      |
| POST   | `/api/carts/{cartId}/items`             | Add a product (adds up if already present) | 200              | 400, 404, 409 |
| PUT    | `/api/carts/{cartId}/items/{productId}` | Change an item's quantity                  | 200              | 400, 404, 409 |
| DELETE | `/api/carts/{cartId}/items/{productId}` | Remove an item                             | 200              | 400, 404      |
| DELETE | `/api/carts/{cartId}/items`             | Empty the cart                             | 200              | 400, 404      |

- `cartId` is a UUID. Every operation returns the updated cart.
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

| Method | Path                       | Description                           | Success          | Errors             |
|--------|----------------------------|---------------------------------------|------------------|--------------------|
| POST   | `/api/orders`              | Checkout: create an order from a cart | 201 + `Location` | 400, 404, 409, 422 |
| GET    | `/api/orders`              | Paginated list, newest first          | 200              | 400                |
| GET    | `/api/orders/{id}`         | Get one order                         | 200              | 400, 404           |
| POST   | `/api/orders/{id}/payment` | Pay an order (`CREATED` → `PAID`)     | 200              | 400, 404, 409, 422 |

Checkout body:

```json
{
  "cartId": "28885163-be77-4905-b6c4-2f57bd52f9ee",   // required
  "customerName": "Ana",                              // required, max 120
  "customerEmail": "ana@example.com",                 // required, valid email
  "shippingAddress": "1 Main St"                      // required, max 300
}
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

List filters: `email` (case-insensitive), `page`, `size` and `sort`.

Order response (`payment` is `null` until the order is paid):

```json
{
  "id": 1, "status": "PAID",
  "customerName": "Ana", "customerEmail": "ana@example.com", "shippingAddress": "1 Main St",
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

| Status | When                                                                                         |
|--------|----------------------------------------------------------------------------------------------|
| 400    | Validation failed, malformed JSON, wrong type (e.g. decimal price), bad parameter or sort field |
| 404    | Unknown product, cart, order or cart item; unknown route                                     |
| 405    | HTTP method not supported                                                                    |
| 409    | Insufficient stock, order not payable in its current status, or concurrent modification     |
| 415    | `Content-Type` other than `application/json`                                                 |
| 422    | Checkout with an empty cart, or payment amount different from the order total               |
| 500    | Unexpected error (logged; details are not exposed)                                           |

## End-to-end example with curl

```bash
# Catalog
curl 'localhost:8080/api/products?q=diver&sort=price,desc'
curl localhost:8080/api/products/1
curl -X POST localhost:8080/api/products -H 'Content-Type: application/json' \
  -d '{"name":"Ocean Diver 200M","price":79900,"stock":10,"category":"diving"}'
curl -X PUT localhost:8080/api/products/9 -H 'Content-Type: application/json' \
  -d '{"name":"Ocean Diver 200M Blue","price":84900,"stock":8,"category":"diving"}'
curl -X DELETE localhost:8080/api/products/9

# Cart
CART=$(curl -s -X POST localhost:8080/api/carts | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
curl -X POST localhost:8080/api/carts/$CART/items -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":2}'
curl -X PUT localhost:8080/api/carts/$CART/items/1 -H 'Content-Type: application/json' -d '{"quantity":1}'
curl -X DELETE localhost:8080/api/carts/$CART/items/1

# Checkout and payment
curl -X POST localhost:8080/api/carts/$CART/items -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":2}'
curl -X POST localhost:8080/api/orders -H 'Content-Type: application/json' \
  -d "{\"cartId\":\"$CART\",\"customerName\":\"Ana\",\"customerEmail\":\"ana@example.com\",\"shippingAddress\":\"1 Main St\"}"
curl -X POST localhost:8080/api/orders/1/payment -H 'Content-Type: application/json' \
  -d '{"method":"CREDIT_CARD","amount":259800}'
curl 'localhost:8080/api/orders?email=ana@example.com'
```

## Tests

- **Unit tests** (`service/*ServiceTest`) use JUnit 5 and Mockito to cover the business rules in
  `ProductService`, `CartService` and `OrderService`. That includes stock checks, money arithmetic and
  payment transitions.
- **Integration tests** (`controller/*ControllerTest`, `OpenApiDocsTest`) use `@IntegrationTest`:
  `@SpringBootTest` with MockMvc on an isolated in-memory H2 database. Each test rolls back, and a local
  `.env` never affects them.
