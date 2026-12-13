package com.blossom.commerce.config;

import com.blossom.commerce.controller.OpenApiSecurity;
import com.blossom.commerce.model.StoreCurrency;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI document served at /v3/api-docs and rendered by Swagger UI at /swagger-ui.html.
 * This is the API reference; the README only covers requirements, setup and architecture.
 */
@Configuration
public class OpenApiConfig {

    private static final String DESCRIPTION = """
            REST API for an online flower shop: authentication, product catalog, shopping cart, \
            checkout and payment.

            ## Authentication
            Register (`POST /api/auth/register`) or log in (`POST /api/auth/login`), then send \
            `Authorization: Bearer <accessToken>`. In this page, use the **Authorize** button.

            | Access | Endpoints |
            |---|---|
            | Public | Health, registration, login, reading the catalog |
            | Any signed-in user | `/api/auth/me`, own cart (`/api/cart`), own orders (checkout, list, read, pay) |
            | ADMIN | Creating, updating and deleting products; reading every order |

            Customers only see and pay their own orders; someone else's order answers `404`.

            ## Money
            Every amount is an integer number of minor units of the store currency \
            (%s with %d decimals). Requests send plain integers, e.g. `"price": 6490`. \
            Responses return `{"amount": 6490, "currency": "%s", "decimals": %d}`; \
            display it as `amount / 10^decimals` (USD 64.90). Fractional numbers are rejected with `400`.

            ## Orders
            `POST /api/orders` creates an order in status `CREATED` with one or more products: from the \
            caller's cart, or from the `items` of the request. Paying it with the exact total moves it to \
            `PAID`. Payment is simulated: no gateway, no card data.

            ## Errors
            Every error uses the `ApiError` body: `timestamp`, `status`, `error`, `message`, `path`, \
            plus `errors` (field and message) for validation failures.

            | Status | When |
            |---|---|
            | 400 | Validation failed, malformed JSON, wrong type, bad parameter or sort field |
            | 401 | Missing, invalid or expired token; wrong login credentials |
            | 403 | Signed in without the required role |
            | 404 | Unknown resource, or someone else's order |
            | 409 | Email already registered, insufficient stock, order not payable, concurrent edit |
            | 422 | Checkout with an empty cart, or payment amount different from the order total |
            """.formatted(StoreCurrency.CODE, StoreCurrency.DECIMALS, StoreCurrency.CODE, StoreCurrency.DECIMALS);

    @Bean
    public OpenAPI blossomOpenApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(OpenApiSecurity.BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Token from POST /api/auth/login or /api/auth/register")))
                .info(new Info()
                        .title("Blossom Commerce API")
                        .version("v1")
                        .description(DESCRIPTION)
                        .license(new License().name("Technical assessment")));
    }
}
