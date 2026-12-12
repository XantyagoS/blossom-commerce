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

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI blossomOpenApi() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(OpenApiSecurity.BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Token from POST /api/auth/login or /api/auth/register")))
                .info(new Info()
                .title("Blossom Commerce API")
                .version("v1")
                .description("""
                        REST API for an online watch store: product catalog, shopping cart and orders.

                        **Money**: every amount is an integer number of minor units of the store currency \
                        (%s with %d decimals, fixed in `StoreCurrency`). Requests send plain integers (e.g. `"price": 129900`); \
                        responses return `{"amount": 129900, "currency": "%s", "decimals": %d}`, \
                        to be displayed as `amount / 10^decimals`.

                        **Authentication**: register or log in under `/api/auth`, then send                         `Authorization: Bearer <accessToken>`. Reading the catalog is public;                         managing it requires the ADMIN role.

                        **Errors** always use the `ApiError` body.
                        """.formatted(StoreCurrency.CODE, StoreCurrency.DECIMALS, StoreCurrency.CODE, StoreCurrency.DECIMALS))
                .license(new License().name("Technical assessment")));
    }
}
