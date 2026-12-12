package com.blossom.commerce.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.blossom.commerce.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class OpenApiDocsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void apiDocsDescribeEveryEndpoint() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Blossom Commerce API"))
                .andExpect(jsonPath("$.info.description", containsString("## Authentication")))
                .andExpect(jsonPath("$.info.description", containsString("## Money")))
                .andExpect(jsonPath("$.info.description", containsString("## Errors")))
                .andExpect(jsonPath("$.info.description", containsString("send `Authorization: Bearer")))
                .andExpect(jsonPath("$.paths['/api/products'].get").exists())
                .andExpect(jsonPath("$.paths['/api/products/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/cart/items/{productId}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/orders'].post.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/orders/{id}/payment'].post.responses['422']").exists())
                .andExpect(jsonPath("$.paths['/api/products'].get.parameters[*].name",
                        hasItems("q", "category", "page", "size", "sort")))
                .andExpect(jsonPath("$.components.schemas.Money").exists())
                .andExpect(jsonPath("$.components.schemas.ApiError").exists());
    }

    @Test
    void swaggerUiIsServed() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));
    }
}
