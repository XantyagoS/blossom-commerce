# Blossom Commerce — Backend

API REST de una tienda en línea: catálogo de productos, carrito de compras y pedidos.

Java 21 · Spring Boot 3.3 · Spring Data JPA · H2 (en memoria) · Bean Validation · Maven.

## Requisitos

- JDK 21 (si tienes varios JDK, `JAVA_HOME` debe apuntar al 21; con Homebrew:
  `export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home`)
- Maven 3.9+

## Comandos

```bash
mvn spring-boot:run     # http://localhost:8080
mvn test                # pruebas unitarias + integración
mvn package             # genera target/blossom-commerce-0.0.1-SNAPSHOT.jar
```

Al arrancar se carga un catálogo de ejemplo de 5 productos (solo si la base está vacía).

Consola H2: http://localhost:8080/h2-console. Usa JDBC URL `jdbc:h2:mem:blossom`, usuario `sa` y contraseña vacía.

## Arquitectura

```
com.blossom.commerce
├── controller   # Endpoints REST (sin lógica de negocio)
├── service      # Reglas de negocio y transacciones; devuelve DTOs
├── repository   # Interfaces Spring Data JPA
├── dto          # Records de request/response con validaciones
├── model        # Entidades JPA
├── exception    # Excepciones de dominio y GlobalExceptionHandler
└── config       # CORS y datos de ejemplo
```

Decisiones de diseño:

- **El carrito se identifica con un UUID**, no con un id secuencial, para que no se pueda adivinar el
  carrito de otra persona (la API no tiene autenticación).
- **El stock se valida al agregar o modificar ítems del carrito, pero solo se descuenta en el checkout.**
  El checkout es transaccional: valida todo el carrito, descuenta stock, crea el pedido y vacía el
  carrito, o no hace nada. `Product` usa bloqueo optimista (`@Version`) para evitar sobreventa en
  compras concurrentes.
- **Las líneas del pedido copian el nombre y el precio del producto.** Editar o eliminar un
  producto no altera los pedidos ya creados.
- Eliminar un producto lo retira de los carritos que lo contengan.
- Los montos usan `BigDecimal` con 2 decimales.

## Configuración y cambio de base de datos

Todo se configura en `src/main/resources/application.yml` mediante variables de entorno:

| Variable               | Por defecto                                             |
|------------------------|---------------------------------------------------------|
| `DB_URL`               | `jdbc:h2:mem:blossom;DB_CLOSE_DELAY=-1;MODE=PostgreSQL` |
| `DB_USERNAME`          | `sa`                                                    |
| `DB_PASSWORD`          | *(vacío)*                                               |
| `DB_DRIVER`            | `org.h2.Driver`                                         |
| `JPA_DDL_AUTO`         | `update`                                                |
| `H2_CONSOLE_ENABLED`   | `true`                                                  |
| `SEED_ENABLED`         | `true`                                                  |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` (lista separada por comas)      |

El driver de PostgreSQL ya está incluido, junto con un perfil `postgres` de ejemplo
(`application-postgres.yml`):

```bash
SPRING_PROFILES_ACTIVE=postgres DB_URL=jdbc:postgresql://localhost:5432/blossom \
DB_USERNAME=blossom DB_PASSWORD=blossom mvn spring-boot:run
```

Para otra base (MySQL, etc.) basta con agregar su driver al `pom.xml` y definir las variables `DB_*`.

## Endpoints

Base URL: `http://localhost:8080`. Todas las peticiones y respuestas usan JSON.

### Salud

| Método | Ruta          | Descripción                      |
|--------|---------------|----------------------------------|
| GET    | `/api/health` | `{"status":"UP"}`                |

### Productos — `/api/products`

| Método | Ruta                 | Descripción                         | Éxito            |
|--------|----------------------|-------------------------------------|------------------|
| GET    | `/api/products`      | Lista paginada con filtros          | 200              |
| GET    | `/api/products/{id}` | Obtiene un producto                 | 200              |
| POST   | `/api/products`      | Crea un producto                    | 201 + `Location` |
| PUT    | `/api/products/{id}` | Reemplaza un producto               | 200              |
| DELETE | `/api/products/{id}` | Elimina un producto                 | 204              |

Parámetros de listado (todos opcionales):

- `q`: busca en el nombre; no distingue mayúsculas y acepta coincidencias parciales.
- `category`: categoría exacta, sin distinguir mayúsculas.
- `page`: empieza en 0.
- `size`: 20 por defecto, máximo 100.
- `sort`: por ejemplo `price,desc` o `name`; el orden por defecto es `id,asc`.

Cuerpo para POST y PUT:

```json
{
  "name": "Ramo de rosas rojas",       // obligatorio, máx. 120
  "description": "Doce rosas rojas",   // opcional, máx. 1000
  "price": 89900.00,                   // obligatorio, > 0, máx. 2 decimales
  "stock": 25,                         // obligatorio, >= 0
  "category": "ramos",                 // opcional, máx. 60
  "imageUrl": "https://..."            // opcional, máx. 500
}
```

Respuesta de producto:

```json
{
  "id": 1, "name": "Ramo de rosas rojas", "description": "Doce rosas rojas",
  "price": 89900.00, "stock": 25, "category": "ramos", "imageUrl": null,
  "createdAt": "2026-12-12T15:25:21.716Z", "updatedAt": "2026-12-12T15:25:21.716Z"
}
```

Los listados paginados (productos y pedidos) responden con:

```json
{ "content": [ ... ], "page": 0, "size": 20, "totalElements": 5, "totalPages": 1 }
```

### Carrito — `/api/carts`

| Método | Ruta                                   | Descripción                                   | Éxito            |
|--------|----------------------------------------|-----------------------------------------------|------------------|
| POST   | `/api/carts`                           | Crea un carrito vacío                         | 201 + `Location` |
| GET    | `/api/carts/{cartId}`                  | Obtiene el carrito                            | 200              |
| POST   | `/api/carts/{cartId}/items`            | Agrega un producto (si ya está, suma cantidad) | 200              |
| PUT    | `/api/carts/{cartId}/items/{productId}` | Cambia la cantidad de un ítem                 | 200              |
| DELETE | `/api/carts/{cartId}/items/{productId}` | Elimina un ítem                               | 200              |
| DELETE | `/api/carts/{cartId}/items`            | Vacía el carrito                              | 200              |

- `cartId` es un UUID. Todas las operaciones devuelven el carrito actualizado.
- Agregar: `{"productId": 1, "quantity": 2}` (cantidad de 1 a 999).
- Modificar: `{"quantity": 3}` (cantidad de 1 a 999).

Respuesta:

```json
{
  "id": "28885163-be77-4905-b6c4-2f57bd52f9ee",
  "items": [
    { "productId": 1, "productName": "Ramo de rosas rojas", "imageUrl": null,
      "unitPrice": 89900.00, "quantity": 3, "lineTotal": 269700.00, "availableStock": 25 }
  ],
  "totalItems": 3,
  "subtotal": 269700.00,
  "createdAt": "...", "updatedAt": "..."
}
```

El carrito muestra el precio vigente del producto. El pedido guarda el precio del momento del checkout.

### Pedidos — `/api/orders`

| Método | Ruta               | Descripción                                   | Éxito            |
|--------|--------------------|-----------------------------------------------|------------------|
| POST   | `/api/orders`      | Checkout: crea un pedido a partir del carrito | 201 + `Location` |
| GET    | `/api/orders`      | Lista paginada (más recientes primero)        | 200              |
| GET    | `/api/orders/{id}` | Obtiene un pedido                             | 200              |

Cuerpo del checkout:

```json
{
  "cartId": "28885163-be77-4905-b6c4-2f57bd52f9ee",   // obligatorio
  "customerName": "Ana",                              // obligatorio, máx. 120
  "customerEmail": "ana@example.com",                 // obligatorio, email válido
  "shippingAddress": "Calle 1 # 2-3"                  // obligatorio, máx. 300
}
```

Filtros del listado: `email` (sin distinguir mayúsculas), `page`, `size` y `sort`.

Respuesta:

```json
{
  "id": 1, "status": "CREATED",
  "customerName": "Ana", "customerEmail": "ana@example.com", "shippingAddress": "Calle 1 # 2-3",
  "items": [
    { "productId": 1, "productName": "Ramo de rosas rojas",
      "unitPrice": 89900.00, "quantity": 3, "lineTotal": 269700.00 }
  ],
  "totalItems": 3, "total": 269700.00, "createdAt": "..."
}
```

## Errores

Todos los errores tienen el mismo formato:

```json
{
  "timestamp": "2026-12-12T15:25:01.658Z",
  "status": 400,
  "error": "Bad Request",
  "message": "La solicitud contiene datos inválidos",
  "path": "/api/products",
  "errors": [
    { "field": "name", "message": "El nombre es obligatorio" },
    { "field": "price", "message": "El precio debe ser mayor que 0" }
  ]
}
```

`errors` solo aparece en los errores de validación.

| Código | Cuándo                                                                                     |
|--------|--------------------------------------------------------------------------------------------|
| 400    | Validación fallida, JSON mal formado, parámetro con tipo inválido u orden por campo inexistente |
| 404    | Producto, carrito, pedido o ítem de carrito inexistente; ruta desconocida                  |
| 405    | Método HTTP no soportado                                                                   |
| 409    | Stock insuficiente o conflicto de concurrencia (reintentar)                                |
| 415    | `Content-Type` distinto de `application/json`                                              |
| 422    | Checkout con el carrito vacío                                                              |
| 500    | Error inesperado (se registra en el log y no se expone el detalle)                         |

## Ejemplo completo con curl

```bash
# Catálogo
curl 'localhost:8080/api/products?q=rosa&sort=price,desc'
curl localhost:8080/api/products/1
curl -X POST localhost:8080/api/products -H 'Content-Type: application/json' \
  -d '{"name":"Lirios","price":45900,"stock":12,"category":"ramos"}'
curl -X PUT localhost:8080/api/products/6 -H 'Content-Type: application/json' \
  -d '{"name":"Lirios blancos","price":49900,"stock":10,"category":"ramos"}'
curl -X DELETE localhost:8080/api/products/6

# Carrito
CART=$(curl -s -X POST localhost:8080/api/carts | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
curl -X POST localhost:8080/api/carts/$CART/items -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":2}'
curl -X PUT localhost:8080/api/carts/$CART/items/1 -H 'Content-Type: application/json' \
  -d '{"quantity":3}'
curl -X DELETE localhost:8080/api/carts/$CART/items/1

# Checkout y consulta de pedidos
curl -X POST localhost:8080/api/carts/$CART/items -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":2}'
curl -X POST localhost:8080/api/orders -H 'Content-Type: application/json' \
  -d "{\"cartId\":\"$CART\",\"customerName\":\"Ana\",\"customerEmail\":\"ana@example.com\",\"shippingAddress\":\"Calle 1 # 2-3\"}"
curl 'localhost:8080/api/orders?email=ana@example.com'
curl localhost:8080/api/orders/1
```

## Pruebas

- **Unitarias** (`service/*ServiceTest`): JUnit 5 + Mockito. Cubren las reglas de negocio de
  `ProductService`, `CartService` y `OrderService`.
- **Integración** (`controller/*ControllerTest`): `@SpringBootTest` + MockMvc contra H2.
  Usan el perfil `test`, sin datos de ejemplo, y cada prueba hace rollback.
