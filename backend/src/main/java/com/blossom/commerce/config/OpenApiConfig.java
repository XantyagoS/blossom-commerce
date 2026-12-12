package com.blossom.commerce.config;

import com.blossom.commerce.model.StoreCurrency;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI blossomOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Blossom Commerce API")
                .version("v1")
                .description("""
                        REST API for an online watch store: product catalog, shopping cart and orders.

                        **Money**: every amount is an integer number of minor units of the store currency \
                        (%s with %d decimals, fixed in `StoreCurrency`). Requests send plain integers (e.g. `"price": 129900`); \
                        responses return `{"amount": 129900, "currency": "%s", "decimals": %d}`, \
                        to be displayed as `amount / 10^decimals`.

                        **Errors** always use the `ApiError` body.
                        """.formatted(StoreCurrency.CODE, StoreCurrency.DECIMALS, StoreCurrency.CODE, StoreCurrency.DECIMALS))
                .license(new License().name("Technical assessment")));
    }
}
